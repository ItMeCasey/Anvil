#!/usr/bin/env bash
# The same seeded machine world with Anvil off twice (control) and on; every line must match. world.sh [switches]
cd "$(dirname "$0")/.." || exit 1
out=$(mktemp -d)
(cd forge-26.1.2 && bash ~/.claude/tools/gradle-slot.sh ./gradlew classes -PdevTools --offline --no-daemon -q) || exit 1
# Two at a time leaves a Gradle slot for other work.
python -I bench/server.py world off > "$out/off" 2>&1 &
python -I bench/server.py world off second > "$out/control" 2>&1 &
wait
python -I bench/server.py world "${1:-on}" second > "$out/on" 2>&1
for f in off control on; do grep "^WORLD " "$out/$f" > "$out/$f.w"; echo "$f: $(wc -l < "$out/$f.w") checkpoints"; done
cmp -s "$out/off.w" "$out/control.w" && echo "control: vanilla repeats itself" || { echo "CONTROL DIFFERS"; diff "$out/off.w" "$out/control.w" | head -4; }
cmp -s "$out/off.w" "$out/on.w" && echo "PASS: Anvil on equals off" || { echo "FAIL: Anvil changes the world"; diff "$out/off.w" "$out/on.w" | head -4; }
cp "$out"/*.w bench/results/ && cp "$out/off" bench/results/world-off.txt && cp "$out/on" bench/results/world-on.txt && cp "$out/control" bench/results/world-control.txt
