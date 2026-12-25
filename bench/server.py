#!/usr/bin/env python3
"""Server benchmark for one build, on this PC. ANVIL_MC picks the game version, 26.1.2 when not set.

server.py fetch                              download the studio mods used by the allmods profile
server.py run vanilla|allmods on|off|NAMES   tick time, single operations and heap; NAMES is a comma list of switches to turn on,
                                             no-NAMES of those to turn off while all others are on
server.py gen on|off|NAMES                   time and processor time per new chunk in every dimension
server.py gensteps on|off|NAMES              the heavy steps of a new chunk, each alone on one thread
server.py gencheck on|off|NAMES [second] [allmods]   a hash of every new chunk
server.py players|redstone|recipes on|off|NAMES [allmods]   20 simulated players in a normal world; redstone, then redstone with dropped items; furnaces and a crafting table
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
MC = os.environ.get("ANVIL_MC", "26.1.2")
MODULE = ROOT / f"forge-{MC}"
RESULTS = ROOT / "bench" / "results" / ("" if MC == "26.1.2" else MC)
MODS = ROOT / "bench" / ("mods" if MC == "26.1.2" else f"mods-{MC}")
SWITCHES = ROOT / "common/src/main/java/com/itmecasey/anvil/config/Switches.java"
MAVEN = "/var/www/maven/com/itmecasey"
BASH = r"C:\Program Files\Git\usr\bin\bash.exe"


DIRECT = os.environ.get("ANVIL_DIRECT") == "1"  # set by buildpc.py on the build PC, where nothing else may run


def gradle(*args):
    """The command that runs Gradle: behind this PC's slot script, or straight on the build PC."""
    if DIRECT:
        return ["cmd", "/c", "gradlew.bat", *args, "--no-daemon", "--console=plain"]
    return [BASH, (Path.home() / ".claude" / "tools" / "gradle-slot.sh").as_posix(), "./gradlew", *args, "--no-daemon"]


def fetch():
    """The newest released Forge jar of every studio mod for this game version (API-only artifacts left out)."""
    script = (f'cd {MAVEN} && for a in *; do case $a in *-api) continue;; esac; '
              'v=$(ls $a | grep -E "^' + re.escape(MC) + r'-forge-[0-9.]+$" | sort -V | tail -1); '
              '[ -n "$v" ] && echo "$a/$v/$a-$v.jar"; done; true')
    out = subprocess.run(["ssh", "-o", "BatchMode=yes", "itmecasey-droplet", script], capture_output=True, text=True, check=True)
    shutil.rmtree(MODS, ignore_errors=True)
    MODS.mkdir(parents=True)
    for path in out.stdout.split():
        subprocess.run(["scp", "-q", "-o", "BatchMode=yes", f"itmecasey-droplet:{MAVEN}/{path}", str(MODS)], check=True)
    print(f"{len(list(MODS.glob('*.jar')))} jars")


def switches(anvil):
    """config/anvil-common.toml with everything on, everything off, or only the named switches on."""
    names = re.findall(r'"((?:memory|logic|culling|network|startup|worldgen)\.\w+)"', SWITCHES.read_text().split("SHARED")[0])
    listed = [] if anvil in ("on", "off") else anvil.removeprefix("no-").split(",")
    if set(listed) - set(names):
        sys.exit(f"unknown switch: {set(listed) - set(names)}")
    wanted = [name for name in names if name not in listed] if anvil == "on" or anvil.startswith("no-") else listed
    lines, section = [], ""
    for name in names:
        module, key = name.split(".")
        if module != section:
            lines.append(f"[{module}]")
            section = module
        lines.append(f"{key} = {'true' if name in wanted else 'false'}")
    return "\n".join(lines) + "\n"


def run(profile, anvil="off", mode="1", folder="run", port=8771):
    with socket.socket() as probe:
        if probe.connect_ex(("127.0.0.1", port)) == 0:
            sys.exit(f"port {port} is taken (a leftover benchmark server?); stop it first")
    out = RESULTS / f"{profile}-{anvil}"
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
    (game / "config" / "anvil-common.toml").write_text(switches(anvil))
    (game / "eula.txt").write_text("eula=true\n")
    kind = "normal" if mode.startswith("gen") or mode == "players" else "flat"
    (game / "server.properties").write_text(f"online-mode=false\nlevel-type=minecraft\\:{kind}\nlevel-seed=1\nmax-tick-time=-1\npause-when-empty-seconds=-1\n"
                                            f"server-ip=127.0.0.1\nserver-port={port}\n")
    env = {**os.environ, "ANVIL_BENCH": mode, "ANVIL_RUN_DIR": folder, "ANVIL_BENCH_OUT": out.as_posix()}
    with open(out / "server.log", "w", encoding="utf-8") as log:
        subprocess.run(gradle("runServer", "-PdevTools"), cwd=MODULE, env=env,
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
    elif sys.argv[1] in ("players", "redstone", "recipes"):
        run(sys.argv[1] + ("-allmods" if "allmods" in sys.argv[3:] else ""), sys.argv[2], sys.argv[1], f"runs/{sys.argv[1]}")
    elif sys.argv[1] in ("gen", "gensteps", "gencheck"):
        second = "second" in sys.argv[3:]
        run(sys.argv[1] + ("2" if second else "") + ("-allmods" if "allmods" in sys.argv[3:] else ""), sys.argv[2], sys.argv[1], "runs/gen2" if second else "runs/gen1", 8772 if second else 8770)  # The client starts in the world of runs/world1.
    else:
        run(*sys.argv[2:4])
