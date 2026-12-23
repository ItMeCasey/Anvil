#!/usr/bin/env bash
# Alternating off and on runs, one at a time. compare.sh vanilla|allmods [rounds]
cd "$(dirname "$0")/.." || exit 1
for round in $(seq "${2:-2}"); do
    for anvil in off on; do
        echo "== $1 $anvil round $round"
        python -I bench/server.py run "$1" $anvil
        rm -rf "bench/results/$1-$anvil-$round" && cp -r "bench/results/$1-$anvil" "bench/results/$1-$anvil-$round"
    done
done
