#!/usr/bin/env python3
"""Runs the benchmarks on the build PC, so nothing else disturbs them. Hold it first: bash ~/.claude/tools/buildpc/hold.sh "Anvil benchmarks" (wait for HELD),
and release it with: touch ~/.claude/buildpc.release

buildpc.py sync                       copy the sources, scripts and bench/mods there
buildpc.py server players on allmods  the same words as server.py
buildpc.py client fly allmods on      the same words as client.py; runs on the build PC's own desktop
buildpc.py fetch NAME                 copy bench/results/NAME back

Its numbers compare only with each other: it has another processor and graphics card than this PC."""
import os
import subprocess
import sys
import threading
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MC = os.environ.get("ANVIL_MC", "26.1.2")
THERE_IN = "" if MC == "26.1.2" else f"{MC}/"
THERE = r"C:\imc-build\bench\anvil"
SSH = ["ssh", "-o", "BatchMode=yes", "-o", "ServerAliveInterval=15", "buildpc"]
PYTHON = r"%LOCALAPPDATA%\Programs\Python\Python310\python.exe"
SETUP = [rf"cd /d {THERE}", r"set GRADLE_USER_HOME=C:\imc-build\gradle", r"set JAVA_HOME=C:\imc-build\jdks\jdk-25.0.4.7-hotspot", "set ANVIL_DIRECT=1", f"set ANVIL_MC={MC}",
         *(f"set {name}={os.environ[name]}" for name in ("ANVIL_CHECK", "ANVIL_QUICK") if name in os.environ)]


def ssh(command, **more):
    return subprocess.run([*SSH, command], **more)


def sync():
    ssh(f"cmd /c if not exist {THERE} mkdir {THERE}", check=True)
    names = ["common", "bench", f"forge-{MC}"]
    skip = [f"--exclude=forge-{MC}/" + name for name in ("build", "run", "runs", ".gradle")] + ["--exclude=bench/results", "--exclude=__pycache__"]
    pack = subprocess.Popen([r"C:\Windows\System32\tar.exe", "-cf", "-", *skip, *names], cwd=ROOT, stdout=subprocess.PIPE)
    ssh(rf"cmd /c tar -xf - -C {THERE}", stdin=pack.stdout, check=True)


def server(*words):
    line = "&".join(  # a space before & would end up in the variable
        [*SETUP, f"{PYTHON} -u bench\\server.py {' '.join(words)}"])
    return ssh(f'cmd /c "{line}"').returncode


def client(*words):
    """The game needs the desktop, so the build PC's own task starts it; that task ends a game whose heartbeat stops."""
    job = ["@echo off", *SETUP, f"{PYTHON} -u bench\\client.py {' '.join(words)} > bench\\client-out.txt 2>&1", r"echo %errorlevel% > C:\imc-build\client\exit.txt"]
    ssh(r"cmd /c more > C:\imc-build\client\job.cmd & del C:\imc-build\client\exit.txt 2>nul", input="\r\n".join(job).encode() + b"\r\n", check=True)
    beat = subprocess.Popen([*SSH, rf"cmd /c {PYTHON} -I C:\imc-build\remote.py beat"], stdin=subprocess.PIPE)
    done = threading.Event()

    def keep():
        while not done.wait(5):
            beat.stdin.write(b"x\n")
            beat.stdin.flush()

    beat.stdin.write(b"x\n")
    beat.stdin.flush()
    threading.Thread(target=keep, daemon=True).start()
    time.sleep(3)
    try:
        ssh("powershell -NoProfile -Command \"Start-ScheduledTask 'IMC Client'; Start-Sleep 5; while ((Get-ScheduledTask 'IMC Client').State -eq 'Running') { Start-Sleep 3 }\"", check=True)
    finally:
        done.set()
        beat.stdin.close()
        beat.wait(30)
    return ssh(rf"cmd /c type {THERE}\bench\client-out.txt").returncode


def fetch(name):
    subprocess.run(["scp", "-q", "-r", "-o", "BatchMode=yes", f"buildpc:C:/imc-build/bench/anvil/bench/results/{THERE_IN}{name}", str(ROOT / "bench" / "results" / THERE_IN / f"buildpc-{name}")], check=True)


if __name__ == "__main__":
    sys.exit({"sync": sync, "server": server, "client": client, "fetch": fetch}[sys.argv[1]](*sys.argv[2:]) or 0)
