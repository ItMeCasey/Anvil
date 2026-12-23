#!/usr/bin/env python3
"""Share of server tick time per target, from a run's recording.  profile.py results/<run>/run.jfr"""
import collections
import re
import subprocess
import sys

JFR = r"C:\Program Files\Microsoft\jdk-25.0.4.7-hotspot\bin\jfr.exe"
KEYS = {"entity ticks": "tickNonPassenger", "  push": "pushEntities", "  entity collisions": "getEntityCollisions", "  move collide": "Entity.collide(",
        "  supporting block": "findSupportingBlock", "  point of interest": "PoiManager", "  path finding": "PathFinder", "  brain": "ai.Brain.",
        "block entities": "tickBlockEntities", "  hopper": "HopperBlockEntity", "  furnace": "FurnaceBlockEntity", "random ticks": "ServerLevel.tickChunk",
        "scheduled ticks": "LevelTicks.tick", "  fluid": "FlowingFluid", "mob spawning": "NaturalSpawner", "chunk map": "ChunkMap.",
        "chunk save": "SerializableChunkData", "world save": "saveAllChunks"}
out = subprocess.run([JFR, "print", "--stack-depth", "64", "--events", "jdk.ExecutionSample", sys.argv[1]], capture_output=True, text=True).stdout
total, count, top = 0, collections.Counter(), collections.Counter()
for event in out.split("jdk.ExecutionSample"):
    if '"Server thread"' not in event or "tickServer" not in event:
        continue
    total += 1
    for name, key in KEYS.items():
        count[name] += key in event
    frame = re.search(r"^\s+(\S+?)\(.*line:", event, re.M)
    top[frame.group(1).split(".")[-2] + "." + frame.group(1).split(".")[-1]] += 1
print("samples", total)
for name in KEYS:
    print(f"{count[name] / max(total, 1):6.1%} {name}")
print("top:", ", ".join(f"{k} {v / total:.1%}" for k, v in top.most_common(12)))
