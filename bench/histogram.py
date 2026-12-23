#!/usr/bin/env python3
"""Biggest differences between two class histograms.  histogram.py results/A results/B"""
import re
import sys
from pathlib import Path


def read(folder):
    rows = re.findall(r"^\s*\d+:\s+(\d+)\s+(\d+)\s+(\S+)", (Path(folder) / "histogram.txt").read_text(), re.M)
    return {name: (int(count), int(size)) for count, size, name in rows}


a, b = read(sys.argv[1]), read(sys.argv[2])
rows = sorted(((b.get(n, (0, 0))[1] - a.get(n, (0, 0))[1], n) for n in a.keys() | b.keys()), key=lambda r: -abs(r[0]))
print(f"total {sum(r[0] for r in rows) / 1e6:+.1f} MB")
for change, name in rows[:14]:
    print(f"{change / 1e6:+8.2f} MB {a.get(name, (0, 0))[0]:>9} -> {b.get(name, (0, 0))[0]:<9} {name}")
