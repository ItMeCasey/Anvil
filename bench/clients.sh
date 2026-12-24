#!/usr/bin/env bash
# Alternating client runs with Anvil off and on, one at a time, then picture comparisons. clients.sh vanilla|allmods [rounds]
cd "$(dirname "$0")/.." || exit 1
r=bench/results
for round in $(seq "${2:-2}"); do
    for anvil in off on; do
        echo "== $1 $anvil round $round"
        python -I bench/client.py run "$1" $anvil 2>&1 | grep "BENCH\|SELFTEST\|did not\|build PC\|[Ee]rror"
        [ -f "$r/client-$1-$anvil/inventory.png" ] || exit 1 # no launch loops
        rm -rf "$r/client-$1-$anvil-$round" && cp -r "$r/client-$1-$anvil" "$r/client-$1-$anvil-$round"
    done
done
echo "== control: off against off" && python -I bench/client.py diff "client-$1-off-1" "client-$1-off-2"
echo "== off against on" && python -I bench/client.py diff "client-$1-off-1" "client-$1-on-1"
