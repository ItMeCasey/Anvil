# Benchmarks

Forge 26.1.2, measured 2026-12-23 on one PC (i7-8700K). Other programs were running, so whole-tick and whole-frame times move by a third
between equal runs; the numbers per operation and the paired ones do not. "All mods" is 34 ItMeCasey mods on the server, 33 on the client.

## How to run

| Command | What it does |
|---|---|
| `bash bench/world.sh` | A seeded machine world (farms, hoppers, furnaces, fluids, redstone) for 1200 ticks: twice with Anvil off, once on. Every block and container must match |
| `bash bench/compare.sh vanilla\|allmods 2` | Server: tick time, time per operation, heap; off and on in turn |
| `bash bench/clients.sh vanilla\|allmods 2` | Client: frame time in seven views, heap, and a pixel comparison of the pictures |
| `python bench/server.py run vanilla logic.hopper_sleep` | Only the named switches on |
| `python bench/histogram.py A B` | Which classes take more or less heap |
| `python bench/profile.py results/<run>/run.jfr` | Share of the server tick per system |

Self test: `MOD_SELFTEST=1 ./gradlew runServer -PdevTools`. Rules: one PC, one run at a time, off and on in turn.

## Whole game

| | Off | On |
|---|---|---|
| Server tick, vanilla, mean (two runs each) | 15.3 and 16.0 ms | 13.1 and 12.3 ms |
| Server tick, all mods, mean (one run each) | 15.0 ms | 12.1 ms |
| Server tick, all mods, slowest 1% | 27.6 ms | 29.2 ms |
| Server heap, vanilla | 216 MB | 219 MB |
| Server heap, all mods | 504 MB | 410 MB |
| Client heap, vanilla | 271 to 275 MB | 271 to 275 MB |
| Client heap, all mods | 663 MB | 548 MB |

The server scene is 400 crowded animals and villagers, 2048 hoppers and 1024 furnaces.
Nearly all of the all-mods memory comes from one block with 479,232 states (`techlights:tech_bar`). A pack without such a block gains a few MB.
In vanilla the saving (3 to 5 MB) is about what loading the mixins costs.

## Per switch

| Switch | Off | On | Result |
|---|---|---|---|
| `memory.state_tables` | 89.3 MB of tables | 0 | -89 MB all mods, -2.2 MB vanilla (states themselves grow by 5.7 and 0.2 MB) |
| `memory.face_cache` | 713,905 arrays | 309 | -22.8 MB all mods, -1 MB vanilla |
| `memory.quads` | 490,540 quads | 267,436 | -14.3 MB all mods, -1.6 MB vanilla, client only |
| `memory.identifiers` | 846,973 strings | 751,061 | about -5 MB all mods, part of it from other switches |
| `logic.entity_lookup` | 1853 ns | 68 ns | 27 times faster per entity move |
| `logic.block_collision` | 2186 ns | 1362 ns | 38% less |
| `logic.poi_search` | 71 us | 1.4 us | 50 times faster per villager search |
| `logic.hopper_sleep` | 223 ns | 34 ns | 6 times faster per idle hopper tick |
| `logic.scheduled_ticks` | 14.9 us | 0.015 us | per tick, 2000 chunks with nothing due |
| `logic.random_ticks` | 54 ns | 59 ns | **no gain** |
| `logic.fluid_spread` | 33.3 us | 29.8 us | 11% less, one run |
| `culling.entities`, `culling.block_entities` | 13.7 to 21.6 ms | 0.7 to 2.3 ms | frame with 384 mobs and 500 chests and heads behind a wall |
| the same, wall with holes | 15.0 to 22.6 ms | 3.7 to 6.0 ms | |
| the same, nothing covered | | 0.15 to 0.26 ms | cost of checking, per frame |
| `culling.particle_batching` | 7.12 and 7.73 ms | 6.16 and 6.86 ms | 11 to 14% less with 16,384 particles, alternating frames |
| `culling.gui_batching` | 0.816 and 2.678 ms | 0.817 and 2.644 ms | **no gain**, creative inventory, alternating frames |
| `network.compression` | 2472 and 60,472 bytes | 600 and 984 bytes | garbage per packet of 2 and 60 KB; **no faster** |
| `network.poi_saving` | 41.9 to 72.8 us | 17.5 to 19.9 us | server thread time per saved chunk |

## Text in the world

Not built, because the game already does it: the glyphs of 200 name tags use one render type from the first to the last, so they go out together.

## Same behavior

- Self test, 15 checks, no failures: 475,586 state changes, 1224 entity and 13,648 block collision searches, 300 point of interest searches,
  5532 scheduled ticks in order, 400 packets byte for byte, seven ways to wake a hopper, points of interest read back from disk.
- `bench/world.sh`: Anvil on equals off, and off equals off.
- Pictures, vanilla: behind a wall, wall with holes, from the side, no wall, inventory: 0 of 921,600 pixels differ. Name tags and signs: 61 pixels, against 84 between two runs with Anvil off.
- Pictures, all mods: the same five views differ by at most 1 pixel, which also differs between two runs with Anvil off. Name tags and signs vary at letter edges from run to run: 1803 to 2008 pixels off against on, 1660 on against on, 410 off against off.
- Particle corners: at most 0.000004 blocks from where JOML puts them.

## Not measured

- A moving camera. A hidden mob is checked again after 50 to 81 ms, so one that comes around a corner can appear a few frames late.
- Large worlds, many players, and long play.
- Mods of other authors.
