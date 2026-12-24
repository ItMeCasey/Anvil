#!/usr/bin/env python3
"""Server benchmark for Forge 26.1.2 on this PC.

server.py fetch                              download the studio mods used by the allmods profile
server.py run vanilla|allmods on|off|NAMES   tick time, single operations and heap; NAMES is a comma list of switches to turn on
server.py gen on|off|NAMES                   time and processor time per new chunk in every dimension
server.py gensteps on|off|NAMES              the heavy steps of a new chunk, each alone on one thread
server.py gencheck on|off|NAMES [second] [allmods]   a hash of every new chunk
server.py world on|off|NAMES [second]        a fixed-seed machine world; prints a hash that must not depend on the switches"""
import os
import platform
import re
import shutil
import socket
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODULE = ROOT / "forge-26.1.2"
MODS = ROOT / "bench" / "mods"
SWITCHES = ROOT / "common/src/main/java/com/itmecasey/anvil/config/Switches.java"
MAVEN = "/var/www/maven/com/itmecasey"
BASH = r"C:\Program Files\Git\usr\bin\bash.exe"


def fetch():
    """The newest released Forge 26.1.2 jar of every studio mod (API-only artifacts left out)."""
    script = (f'cd {MAVEN} && for a in *; do case $a in *-api) continue;; esac; '
              'v=$(ls $a | grep -E "^26\\.1\\.2-forge-[0-9.]+$" | sort -V | tail -1); '
              '[ -n "$v" ] && echo "$a/$v/$a-$v.jar"; done; true')
    out = subprocess.run(["ssh", "-o", "BatchMode=yes", "itmecasey-droplet", script], capture_output=True, text=True, check=True)
    shutil.rmtree(MODS, ignore_errors=True)
    MODS.mkdir(parents=True)
    for path in out.stdout.split():
        subprocess.run(["scp", "-q", "-o", "BatchMode=yes", f"itmecasey-droplet:{MAVEN}/{path}", str(MODS)], check=True)
    print(f"{len(list(MODS.glob('*.jar')))} jars")


def switches(anvil):
    """config/anvil.properties with everything on, everything off, or only the named switches on."""
    names = re.findall(r'"((?:memory|logic|culling|network|startup|worldgen)\.\w+)"', SWITCHES.read_text())
    wanted = names if anvil == "on" else [] if anvil == "off" else anvil.split(",")
    if set(wanted) - set(names):
        sys.exit(f"unknown switch: {set(wanted) - set(names)}")
    return "".join(f"{name}={'true' if name in wanted else 'false'}\n" for name in names)


def run(profile, anvil="off", mode="1", folder="run", port=8771):
    with socket.socket() as probe:
        if probe.connect_ex(("127.0.0.1", port)) == 0:
            sys.exit(f"port {port} is taken (a leftover benchmark server?); stop it first")
    out = ROOT / "bench" / "results" / f"{profile}-{anvil}"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True, exist_ok=True)
    game = MODULE / folder
    for name in ("world", "mods"):
        shutil.rmtree(game / name, ignore_errors=True)
    (game / "mods").mkdir(parents=True, exist_ok=True)
    if profile.endswith("allmods"):
        for jar in MODS.glob("*.jar"):
            shutil.copy(jar, game / "mods")
    (game / "config").mkdir(exist_ok=True)
    (game / "config" / "anvil.properties").write_text(switches(anvil))
    (game / "eula.txt").write_text("eula=true\n")
    kind = "normal" if mode.startswith("gen") else "flat"
    (game / "server.properties").write_text(f"online-mode=false\nlevel-type=minecraft\\:{kind}\nlevel-seed=1\nmax-tick-time=-1\npause-when-empty-seconds=-1\n"
                                            f"server-ip=127.0.0.1\nserver-port={port}\n")
    env = {**os.environ, "ANVIL_BENCH": mode, "ANVIL_RUN_DIR": folder, "ANVIL_BENCH_OUT": out.as_posix()}
    slot = (Path.home() / ".claude" / "tools" / "gradle-slot.sh").as_posix()
    with open(out / "server.log", "w", encoding="utf-8") as log:
        subprocess.run([BASH, slot, "./gradlew", "runServer", "-PdevTools", "--no-daemon"], cwd=MODULE, env=env,
                       stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, timeout=1800)
    shutil.rmtree(game / "mods", ignore_errors=True)  # left behind, the jars would join the self test
    text = (out / "server.log").read_text(encoding="utf-8", errors="replace")
    print("\n".join(line[line.index(k):] for line in text.splitlines() for k in ("BENCH ", "SELFTEST ", "WORLD ", "GEN ") if k in line))
    # Numbers are only comparable on one machine; gradle-slot can send work to the build PC.
    (out / "machine.txt").write_text(f"{platform.node()} {platform.processor()} threads={os.cpu_count()}\n")
    if "on the build PC" in text:
        sys.exit("this run went to the build PC; its numbers are not comparable")
    if "BENCH DONE" not in text:
        sys.exit(f"the run did not finish; see {out / 'server.log'}")


if __name__ == "__main__":
    if sys.argv[1] == "fetch":
        fetch()
    elif sys.argv[1] == "world":
        # Two at a time are fine here: these runs compare results, not speed.
        second = len(sys.argv) > 3 and sys.argv[3] == "second"
        run("world2" if second else "world", sys.argv[2], "world", "runs/world2" if second else "runs/world1", 8772 if second else 8770)
    elif sys.argv[1] in ("gen", "gensteps", "gencheck"):
        second = "second" in sys.argv[3:]
        run(sys.argv[1] + ("2" if second else "") + ("-allmods" if "allmods" in sys.argv[3:] else ""), sys.argv[2], sys.argv[1], "runs/gen2" if second else "runs/gen1", 8772 if second else 8770)  # The client starts in the world of runs/world1.
    else:
        run(*sys.argv[2:4])
