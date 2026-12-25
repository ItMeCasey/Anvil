#!/usr/bin/env python3
"""Client benchmark on the hidden desktop, on this PC.

client.py run vanilla|allmods on|off|NAMES   load time, heap, CPU time per frame in seven views, pictures of four of them
client.py shadows JAR on|off|NAMES [no-pack]   the same with a shader mod and the pack in bench/shaderpack: only shadows of hidden mobs can be seen
client.py fly vanilla|allmods on|off|NAMES   frames and recordings while flying over new land, over known land, and turning; needs the world of "server.py players"
client.py diff A B                           pixels that differ between the pictures of two runs, e.g. client-vanilla-off client-vanilla-on

Needs a world made by "server.py world off" once."""
import json
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from server import BASH, DIRECT, MODS, MODULE, RESULTS, ROOT, gradle, switches  # noqa: E402

DESKTOP = "AnvilBench"
FOLDER = "runs/client"
OPTIONS = ("onboardAccessibility:false", "tutorialStep:none", "skipMultiplayerWarning:true", "joinedFirstServer:true", "pauseOnLostFocus:false", "enableVsync:false",
           "maxFps:260", "renderDistance:8", "simulationDistance:5", "renderClouds:\"false\"", "guiScale:2", "inactivityFpsLimit:\"minimized\"", "bobView:true", "fov:0.0")

FLY_OPTIONS = tuple(option for option in OPTIONS if not option.startswith(("renderDistance", "simulationDistance", "renderClouds"))) + (
    "renderDistance:12", "simulationDistance:8", "renderClouds:\"true\"")


def shadows(jar, anvil, pack="pack"):
    run(f"shadows-{pack}", anvil, Path(jar))


def fly(profile, anvil):
    run(profile, anvil, mode="fly")


def config():
    """Opens the config screen, flips a switch, and reads the file; pictures in the results folder."""
    run("config", "on", mode="config")


def run(profile, anvil, shader_mod=None, mode="1"):
    out = RESULTS / f"{'fly' if mode == 'fly' else 'client'}-{profile}-{anvil}"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    game = MODULE / FOLDER
    for name in ("mods", "saves"):
        for _ in range(60):  # a game that is still closing holds its files
            shutil.rmtree(game / name, ignore_errors=True)
            if not (game / name).exists():
                break
            time.sleep(1)
    (game / "mods").mkdir(parents=True)
    shutil.copytree(MODULE / ("runs/players/world" if mode == "fly" else "runs/world1/world"), game / "saves" / "anvil", ignore=shutil.ignore_patterns("session.lock"))
    if profile == "allmods":
        for jar in MODS.glob("*.jar"):
            shutil.copy(jar, game / "mods")
    (game / "config").mkdir(exist_ok=True)
    if shader_mod:
        shutil.copy(shader_mod, game / "mods")
        (game / "shaderpacks").mkdir(exist_ok=True)
        shutil.make_archive(str(game / "shaderpacks" / "AnvilTest"), "zip", ROOT / "bench" / "shaderpack")
        (game / "config" / "opal.json").write_text(json.dumps({"enabled": profile.endswith("-pack") and "no-pack" not in profile, "pack": "AnvilTest.zip"}))
    (game / "config" / "anvil-common.toml").write_text(switches(anvil))
    # The studio's mods together go over Forge's limit for channel names; Forge then sometimes refuses the login (see BENCHMARKS.md).
    (game / "config" / "forge-common.toml").write_text("[general]\n\tchannelListLimit = 65536\n")
    (game / "options.txt").write_text("\n".join(FLY_OPTIONS if mode == "fly" else OPTIONS) + "\n")
    environment = {**os.environ, "ANVIL_BENCH": mode, "ANVIL_BENCH_OUT": out.as_posix(), "ANVIL_RUN_DIR": FOLDER, **({"ANVIL_SHADOWS": "1"} if shader_mod else {})}
    text = (direct if DIRECT else hidden)(game, out, environment)
    shutil.rmtree(game / "mods", ignore_errors=True)
    (out / "client.log").write_text(text, encoding="utf-8")
    print("\n".join(line[line.index(k):] for line in text.splitlines() for k in ("BENCH ", "SELFTEST ") if k in line))
    if "on the build PC" in text:
        sys.exit("this run went to the build PC; not comparable")
    if "BENCH DONE" not in text:
        sys.exit(f"the run did not finish; see {out / 'client.log'}")


def direct(game, out, env):
    """On the build PC, already on its own desktop."""
    log = out / "game.log"
    with open(log, "wb") as file:
        process = subprocess.Popen(gradle("runClient", "-PdevTools"), cwd=MODULE, env=env, stdout=file, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        try:
            process.wait(900)
        except subprocess.TimeoutExpired:
            subprocess.run(["taskkill", "/t", "/f", "/pid", str(process.pid)], capture_output=True)
    return log.read_text(encoding="utf-8", errors="replace")


def hidden(game, out, env):
    """On the hidden desktop of this PC."""
    # ForgeGradle refuses to work offline when its version list is old; this refreshes it.
    subprocess.run(gradle("help", "-q"), cwd=MODULE, stdin=subprocess.DEVNULL, check=True)
    log = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
    log.parent.mkdir(exist_ok=True)
    log.write_text("")
    launcher = ["powershell", "-NoProfile", "-File", str(Path.home() / ".claude" / "tools" / "launch-isolated.ps1")]
    slot = (Path.home() / ".claude" / "tools" / "gradle-slot.sh").as_posix()
    # --offline also keeps gradle-slot from sending the game to the build PC, which has different hardware.
    command = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{slot}" ./gradlew runClient -PdevTools --offline --no-daemon'
    subprocess.run(launcher + ["-Run", "-WaitMinutes", "180", "-Desktop", DESKTOP, "-WorkDir", str(MODULE), "-RunDir", str(game), "-Command", command], env=env, check=True)
    text = ""
    deadline = time.time() + (800 if os.environ.get("ANVIL_CHECK") else 400)  # The checks repeat the slow way.
    ends = ("BENCH DONE", "BUILD FAILED", "Crash report saved", "BUILD SUCCESSFUL")
    while time.time() < deadline and not any(end in text for end in ends):
        time.sleep(2)
        text = log.read_text(encoding="utf-8", errors="replace")
    for _ in range(0 if out.name.startswith("client-config") else 40):  # the recording is written while the game closes
        time.sleep(1)
        if (out / "run.jfr").exists() and (out / "run.jfr").stat().st_size:
            break
    time.sleep(2)
    subprocess.run(launcher + ["-Kill", "-Desktop", DESKTOP, "-WorkDir", str(MODULE)], capture_output=True)
    # A game that failed while starting can stay behind; only this run's game has this recording path.
    subprocess.run(["powershell", "-NoProfile", "-Command", "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { $_.CommandLine -like '*"
                    + f"{out.name}/run.jfr" + "*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }"], capture_output=True)
    return text


def diff(first, second):
    from PIL import Image, ImageChops
    for a in sorted((RESULTS / first).glob("*.png")):
        b = RESULTS / second / a.name
        one, two = Image.open(a).convert("RGB"), Image.open(b).convert("RGB")
        change = ImageChops.difference(one, two).convert("L").point(lambda v: 255 if v > 8 else 0)
        print(f"{a.name}: {sum(change.histogram()[255:])} of {one.width * one.height} pixels differ, area {change.getbbox()}")


if __name__ == "__main__":
    {"run": run, "fly": fly, "config": config, "shadows": shadows, "diff": diff}[sys.argv[1]](*sys.argv[2:5])
