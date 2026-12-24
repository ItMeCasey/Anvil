#!/usr/bin/env python3
"""Where the time of world generation goes, all threads.  genprofile.py results/<run>/run.jfr"""
import collections
import re
import subprocess
import sys

JFR = r"C:\Program Files\Microsoft\jdk-25.0.4.7-hotspot\bin\jfr.exe"
out = subprocess.run([JFR, "print", "--stack-depth", "64", "--events", "jdk.ExecutionSample", sys.argv[1]], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
steps, own, within, total = collections.Counter(), collections.Counter(), collections.Counter(), 0
for event in out.split("jdk.ExecutionSample")[1:]:
    frames = [m.group(1) for m in re.finditer(r"^\s+(?:stackTrace = \[\s*)?([\w.$/<>]+)\(.*?\)\s+line:", event, re.M)]
    if not any("levelgen" in f or "ChunkStatusTasks" in f or "lighting" in f or "biome" in f for f in frames):
        continue
    total += 1
    step = next((f.split(".")[-1] for f in frames if "ChunkStatusTasks." in f), "light" if any("lighting" in f for f in frames) else "other")
    steps[step] += 1
    short = [".".join(f.split(".")[-2:]) for f in frames]
    own[short[0]] += 1
    for f in set(short):
        within[f] += 1
print("samples", total)
print("steps:", ", ".join(f"{k} {v / total:.1%}" for k, v in steps.most_common(16)))
print("own:\n  " + "\n  ".join(f"{v / total:6.1%} {k}" for k, v in own.most_common(45)))
print("within:\n  " + "\n  ".join(f"{v / total:6.1%} {k}" for k, v in within.most_common(90)))
