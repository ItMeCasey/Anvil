#!/usr/bin/env python3
"""Client load time and heap at the title screen, on the hidden desktop, on this PC.  client.py vanilla|allmods on|off"""
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODULE = ROOT / "forge-26.1.2"
DESKTOP = "AnvilBench"


def run(profile, anvil):
    out = ROOT / "bench" / "results" / f"client-{profile}-{anvil}"
    out.mkdir(parents=True, exist_ok=True)
    game = MODULE / "run"
    shutil.rmtree(game / "mods", ignore_errors=True)
    (game / "mods").mkdir(parents=True)
    if profile == "allmods":
        for jar in (ROOT / "bench" / "mods").glob("*.jar"):
            shutil.copy(jar, game / "mods")
    (game / "config").mkdir(exist_ok=True)
    switch = "true" if anvil == "on" else "false"
    (game / "config" / "anvil.properties").write_text(f"memory.state_tables={switch}\nmemory.face_cache={switch}\n")
    (game / "options.txt").write_text("onboardAccessibility:false\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\n")
    log = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
    log.parent.mkdir(exist_ok=True)
    log.write_text("")
    launcher = ["powershell", "-NoProfile", "-File", str(Path.home() / ".claude" / "tools" / "launch-isolated.ps1")]
    slot = (Path.home() / ".claude" / "tools" / "gradle-slot.sh").as_posix()
    # --offline also keeps gradle-slot from sending the game to the build PC, which has different hardware.
    command = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{slot}" ./gradlew runClient -PdevTools --offline --no-daemon'
    env = {**os.environ, "ANVIL_BENCH": "1", "ANVIL_BENCH_OUT": out.as_posix()}
    subprocess.run(launcher + ["-Run", "-Desktop", DESKTOP, "-WorkDir", str(MODULE), "-Command", command], env=env, check=True)
    text = ""
    deadline = time.time() + 420
    while time.time() < deadline and "BENCH DONE" not in text and "BUILD FAILED" not in text and "Crash report saved" not in text:
        time.sleep(5)
        text = log.read_text(encoding="utf-8", errors="replace")
    time.sleep(5)
    subprocess.run(launcher + ["-Kill", "-Desktop", DESKTOP, "-WorkDir", str(MODULE)], capture_output=True)
    shutil.rmtree(game / "mods", ignore_errors=True)
    (out / "client.log").write_text(text, encoding="utf-8")
    print("\n".join(line[line.index(k):] for line in text.splitlines() for k in ("BENCH ", "SELFTEST ") if k in line))
    if "on the build PC" in text:
        sys.exit("this run went to the build PC; not comparable")
    if "BENCH DONE" not in text:
        sys.exit(f"the run did not finish; see {out / 'client.log'}")


if __name__ == "__main__":
    run(*sys.argv[1:3])
