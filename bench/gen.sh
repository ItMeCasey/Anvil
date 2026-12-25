#!/usr/bin/env bash
# The same new chunks with Anvil off twice (control) and on; every line must match. gen.sh [switches]
cd "$(dirname "$0")/.." || exit 1
mc=${ANVIL_MC:-26.1.2}
out=bench/results/gencheck
[ "$mc" = 26.1.2 ] || out=bench/results/$mc/gencheck
mkdir -p "$out"
# The off runs are kept until the check itself changes. The first run compiles; only then do two run side by side.
if [ ! -s "$out/control.w" ] || [ forge-$mc/src/dev/java/com/itmecasey/anvil/forge/dev/GenRun.java -nt "$out/control.w" ]; then
  python -I bench/server.py gencheck off > "$out/off" 2>&1
  python -I bench/server.py gencheck off second > "$out/control" 2>&1 &
fi
python -I bench/server.py gencheck "${1:-on}" > "$out/on" 2>&1
wait
for f in off control on; do grep "^GEN " "$out/$f" > "$out/$f.w"; echo "$f: $(wc -l < "$out/$f.w") chunks"; done
cmp -s "$out/off.w" "$out/control.w" && echo "control: vanilla repeats itself" || echo "CONTROL DIFFERS in $(diff "$out/off.w" "$out/control.w" | grep -c '^<') chunks"
cmp -s "$out/off.w" "$out/on.w" && [ -s "$out/on.w" ] && echo "PASS: Anvil on equals off" || { echo "FAIL: $(diff "$out/off.w" "$out/on.w" | grep -c '^<') chunks differ"; diff "$out/off.w" "$out/on.w" | head -4; }
