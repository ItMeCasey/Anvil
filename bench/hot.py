#!/usr/bin/env python3
"""Hot methods of one thread in a recording, by own time, by time within, and by garbage made.  hot.py results/<run>/run.jfr "Server thread" [method the stack must hold]
A sample in native code (drawing, waiting for the graphics card) counts double, because those are taken half as often; it is named by the Java method that called it."""
import collections
import re
import subprocess
import sys

JFR = r"C:\Program Files\Microsoft\jdk-25.0.4.7-hotspot\bin\jfr.exe"


def events(kind):
    out = subprocess.run([JFR, "print", "--stack-depth", "64", "--events", kind, sys.argv[1]], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
    for event in re.split(r"^" + re.escape(kind) + r" \{", out, flags=re.M)[1:]:
        if f'"{sys.argv[2]}' in event:
            yield event, [".".join(m.group(1).split(".")[-2:]) for m in re.finditer(r"^\s+(?:stackTrace = \[\s*)?([\w.$/<>]+)\(.*?\)\s+line:", event, re.M)]


def table(title, counter, total, rows):
    print(f"== {title}")
    for name, amount in counter.most_common(rows):
        print(f"{amount / total:6.1%} {name}")


need = sys.argv[3] if len(sys.argv) > 3 else ""
own, within, total = collections.Counter(), collections.Counter(), 0
for kind, weight in (("jdk.ExecutionSample", 1), ("jdk.NativeMethodSample", 2)):
    for _, frames in events(kind):
        if frames and any(need in f for f in frames):
            total += weight
            own[frames[0] + (" (native)" if weight == 2 else "")] += weight
            within.update(dict.fromkeys(frames, weight))
print("samples", total)
table("own time", own, max(total, 1), 40)
table("within", within, max(total, 1), 90)
garbage, where, weight = collections.Counter(), collections.Counter(), 0
for event, frames in events("jdk.ObjectAllocationSample"):
    size = re.search(r"weight = ([\d.,]+) (\w+)", event)
    if frames and size and any(need in f for f in frames):
        amount = float(size.group(1).replace(",", "")) * {"bytes": 1, "kB": 1e3, "MB": 1e6}.get(size.group(2), 1)
        weight += amount
        garbage[re.search(r"objectClass = ([\w.$\[\]]+)", event).group(1)] += amount
        where[" < ".join(f for f in frames[:4])] += amount
table("garbage by class", garbage, max(weight, 1), 15)
table("garbage by place", where, max(weight, 1), 30)
