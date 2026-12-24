#!/usr/bin/env python3
"""Where client startup time goes, from a run's recording: samples per 5 seconds and thread group, and the busiest calls.  startup.py results/<run>/run.jfr [from] [to] [thread]"""
import collections
import re
import subprocess
import sys
from datetime import datetime

JFR = r"C:\Program Files\Microsoft\jdk-25.0.4.7-hotspot\bin\jfr.exe"
OURS = re.compile(r"^(net\.minecraft|com\.mojang|net\.minecraftforge|com\.itmecasey|cpw|org\.spongepowered|com\.google\.gson|com\.llamalad7)")
out = subprocess.run([JFR, "print", "--stack-depth", "64", "--events", "jdk.ExecutionSample,jdk.NativeMethodSample", sys.argv[1]], capture_output=True, text=True, errors="replace").stdout
low, high = float(sys.argv[2]) if len(sys.argv) > 2 else 0, float(sys.argv[3]) if len(sys.argv) > 3 else 1e9
start, timeline = None, collections.defaultdict(collections.Counter)
inclusive, leaf, threads = collections.Counter(), collections.Counter(), collections.Counter()
for event in re.split(r"^jdk\.(?:Execution|NativeMethod)Sample", out, flags=re.M)[1:]:
    at = re.search(r"startTime = (\d+:\d+:\d+\.\d+)", event)
    thread = re.search(r'sampledThread = "([^"]*)"', event)
    if not at or not thread:
        continue
    frames = re.findall(r"^\s+(\S+?)\(.*?\)\s+line:", event, re.M)
    if not frames or frames[0].startswith(("sun.nio.ch", "java.net", "sun.nio.fs.WindowsNative")):
        continue
    now = datetime.strptime(at.group(1), "%H:%M:%S.%f")
    start = start or now
    second = (now - start).total_seconds()
    group = re.sub(r"[-#]?\d+$", "", thread.group(1))
    timeline[int(second // 5) * 5][group] += 1
    if low <= second < high and (len(sys.argv) < 5 or sys.argv[4] in group):
        threads[group] += 1
        leaf[frames[0]] += 1
        inclusive.update({f for f in frames if OURS.match(f)})
for second in sorted(timeline):
    print(f"{second:4} s", ", ".join(f"{k} {v}" for k, v in timeline[second].most_common(4)))
total = max(sum(threads.values()), 1)
print("samples", total)
for title, counter, many in (("calls (with what they call)", inclusive, 60), ("own time", leaf, 30)):
    print("==", title)
    for name, count in counter.most_common(many):
        print(f"{count / total:6.1%} {name}")
