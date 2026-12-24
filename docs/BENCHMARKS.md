# Benchmarks

Forge 26.1.2, measured 2026-12-23 on one PC (i7-8700K). Other programs were running, so whole-tick and whole-frame times move by a third
between equal runs; the numbers per operation and the paired ones do not. "All mods" is all 38 ItMeCasey mods, the newest releases on the evening of 2026-12-23, none left out.

## How to run

| Command | What it does |
|---|---|
| `bash bench/world.sh` | A seeded machine world (farms, hoppers, furnaces, fluids, redstone) for 1200 ticks: twice with Anvil off, once on. Every block and container must match |
| `bash bench/compare.sh vanilla\|allmods 2` | Server: tick time, time per operation, heap; off and on in turn |
| `bash bench/clients.sh vanilla\|allmods 2` | Client: frame time in seven views, heap, and a pixel comparison of the pictures |
| `python bench/client.py shadows JAR on [no-pack]` | A shader mod's jar with our own small pack: mobs behind walls, only their shadows in view |
| `python bench/server.py run vanilla logic.hopper_sleep` | Only the named switches on |
| `python bench/histogram.py A B` | Which classes take more or less heap |
| `python bench/profile.py results/<run>/run.jfr` | Share of the server tick per system |
| `python bench/startup.py results/<run>/run.jfr` | Where the startup time goes |
| `ANVIL_CHECK=1 python bench/client.py run allmods on` | Startup work against the game's own, each step timed both ways, and a resource reload |

Self test: `MOD_SELFTEST=1 ./gradlew runServer -PdevTools`. Rules: one PC, one run at a time, off and on in turn.

## Whole game

| | Off | On |
|---|---|---|
| Server tick, vanilla, mean (two runs each) | 15.3 and 16.0 ms | 13.1 and 12.3 ms |
| the same with the mob, path and explosion switches, busier PC | 25.8 and 23.3 ms | 15.1 and 19.3 ms |
| Server tick, all mods, mean (two runs each) | 19.5 and 18.3 ms | 14.8 and 20.5 ms |
| the same with the mob, path and explosion switches, one run each | 26.2 ms | 22.5 ms |
| Server tick, all mods, all switches with lighting, mean (two runs each) | 25.9 and 26.1 ms | 19.6 and 20.9 ms |
| the same, slowest 1% | 65.4 and 63.6 ms | 46.5 and 44.0 ms |
| Server tick, all mods, slowest 1% | 38.3 and 45.4 ms | 37.7 and 48.6 ms |
| Server heap, vanilla | 216 MB | 219 MB |
| Server heap, all mods | 505 MB | 398 MB |
| Client heap, vanilla | 270 and 273 MB | 269 and 267 MB |
| Client heap, all mods | 664 and 665 MB | 488 and 489 MB |
| Client start to title screen, all mods | 163 and 171 s | 69 and 52 s |
| Client start to title screen, vanilla | 53 and 39 s | 41 and 36 s |
| Client frame, all mods, mobs behind a wall | 16.6 and 22.4 ms | 1.4 and 3.2 ms |
| the same, wall with holes | 16.1 and 21.1 ms | 3.4 and 7.8 ms |
| the same, from the side | 13.6 and 20.7 ms | 0.9 and 2.2 ms |
| the same, no wall | 15.2 and 21.3 ms | 14.3 and 20.8 ms |
| Client frame, all mods, 200 name tags and signs | 26.5 and 35.4 ms | 27.6 and 36.3 ms |

The first all-mods tick measurement (18.3 to 19.5 ms off, 14.8 and 20.5 ms on) showed no proven gain. The latest one, with all switches, does: both runs with Anvil on are 5 to 6 ms faster than both without.
The PC was busy in all of them, so it still has to be measured on a quiet one.

**Start times are from a development client on a busy PC**, so the seconds are rough. All launches that evening: 80 to 171 s off, 47 to 87 s on. In each of the three pairs run back to back, on was faster (92 and 61 s, 163 and 69 s, 171 and 52 s).
In vanilla the difference is within what two equal runs differ by.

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
| `memory.unbaked_models` | 530 MB | 489 MB | client heap, all mods, the other switches on in both |
| `logic.entity_lookup` | 1853 ns | 68 ns | 27 times faster per entity move |
| `logic.block_collision` | 2186 ns | 1362 ns | 38% less |
| `logic.poi_search` | 71 us | 1.4 us | 50 times faster per villager search |
| `logic.hopper_sleep` | 223 ns | 34 ns | 6 times faster per idle hopper tick |
| `logic.scheduled_ticks` | 14.9 us | 0.015 us | per tick, 2000 chunks with nothing due |
| `logic.random_ticks` | 54 ns | 59 ns | **no gain** |
| `logic.fluid_spread` | 30.2 to 35.3 us | 30.5 to 44.5 us | **no gain**; an earlier single run that showed 11% less did not repeat |
| `logic.path_types` | 2.77 to 3.73 ms | 1.98 to 2.11 ms | a zombie's path through mixed blocks; an iron golem's: 0.91 to 1.24 ms, 0.58 to 0.71 ms |
| `logic.brain` | 1.87 to 1.91 us | 0.65 to 1.03 us | the walk over 60 idle behaviors. **Small**: a villager's whole brain tick is about 15 us, and its difference is lost in noise |
| `logic.line_of_sight` | 685 to 1001 ns | 281 to 443 ns | per look |
| `logic.nearest_target` | 313 to 429 us | 47 to 69 us | search among 400 mobs; the nearby-mob sensor: 29 to 32 us, 20 to 22 us, but no gain with all mods (34 and 35 us) |
| `logic.explosions` | 1.60 to 2.31 ms | 0.32 to 0.34 ms | TNT in mixed blocks; radius 8: 2.9 to 4.3 ms, 0.91 to 0.98 ms |
| the same, 300 TNT stacked beside it | 6.3 to 8.4 ms | 0.44 to 0.47 ms | |
| `logic.light_spread` | 2.10 to 2.38 ms | 1.22 to 1.23 ms | lighting a new chunk; one light placed or removed: 0.70 to 0.76 ms, 0.21 to 0.33 ms; a roof of 32 by 32 slabs: 9.4 to 9.8 ms, 5.5 to 5.6 ms |
| `logic.light_storage` | 87 to 88 us | 46 to 48 us | one stone placed or removed with 1681 chunks loaded; **no gain** in a small world (49 chunks). Reading a light value: 38 to 40 ns, 42 to 43 ns, so **10% slower** |
| `logic.light_sources` | 56 to 71 us | 37 to 43 us | where the sky ends, per new chunk |
| `culling.entities`, `culling.block_entities` | 13.7 to 21.6 ms | 0.7 to 2.3 ms | frame with 384 mobs and 500 chests and heads behind a wall |
| the same, wall with holes | 15.0 to 22.6 ms | 3.7 to 6.0 ms | |
| the same, nothing covered | | 0.15 to 0.26 ms | cost of checking, per frame |
| `culling.particle_batching` | 7.12 and 7.73 ms | 6.16 and 6.86 ms | 11 to 14% less with 16,384 particles, alternating frames; 8 and 14% with all mods |
| `culling.gui_batching` | 0.816 and 2.678 ms | 0.817 and 2.644 ms | **no gain**, creative inventory, alternating frames |
| `network.compression` | 2472 and 60,472 bytes | 600 and 984 bytes | garbage per packet of 2 and 60 KB; **no faster** |
| `network.poi_saving` | 41.9 to 72.8 us | 17.5 to 19.9 us | server thread time per saved chunk |
| `startup.model_dependencies` | 49.9 to 64.6 s | 0.09 s | all mods, busy PC; runs beside the next row, so do not add them |
| `startup.multipart_models` | 22.1 to 36.7 s | 0.7 s | the same; 511,245 states share 24,779 models |
| `startup.shape_cache` | 4.6 to 4.8 s | 1.6 to 2.0 s | all mods, at startup and at every world open; 713,972 states share 20,966 caches |
| the three `startup` switches together | 549 to 551 MB | 529 to 530 MB | client heap, all mods |

The rows from `logic.path_types` to `logic.explosions` are the range of four short runs each way (`ANVIL_QUICK=1 python bench/server.py run vanilla on`).

The `light` rows are times on the light thread (server) or the render thread (client), the game's own classes and the live ones in the same launch, with only that switch on
(`ANVIL_QUICK=light python bench/server.py run vanilla logic.light_spread`; `ANVIL_QUICK=light_pairs` for the small ones). The test world is made up: hills, caves, water, trees, lava and lamps.

Tried and taken out: a search for a new chunk's light blocks without creating a position per block (118 to 129 us off, 125 to 147 us on). Also a shortcut for the flag checks of `GoalSelector`. It was slower (316 to 569 ns off, 335 to 615 ns on).

## Text in the world

Not built, because the game already does it: the glyphs of 200 name tags use one render type from the first to the last, so they go out together.

## Same behavior

- Self test, 29 checks, no failures: 475,586 state changes, 1224 entity and 13,648 block collision searches, 300 point of interest searches,
  5532 scheduled ticks in order, 400 packets byte for byte, seven ways to wake a hopper, points of interest read back from disk.
- Mobs and explosions: 38,736 path types, 20,000 looks, 400 target searches, 64,459 behavior steps in order, 277,716 exploded blocks in order, 4000 exposures, 2287 pushes: 0 wrong.
- Light: 360 rounds of changes in three made-up worlds and the loaded level, 1,197,092 steps: every light value, every section reported to players and every step count the same as the game's own engine.
- `bench/world.sh`: Anvil on equals off, and off equals off. A chain of TNT is part of it, and every light value is in the comparison.
- Pictures, vanilla: behind a wall, wall with holes, from the side, no wall, inventory: 0 of 921,600 pixels differ. Name tags and signs: 61 pixels, against 84 between two runs with Anvil off.
- Pictures, all mods: the same five views: 0 of 921,600 pixels differ. Name tags and signs vary at letter edges from run to run: 1595 and 418 pixels off against on, 1434 off against off.
- Later runs with the `startup` switches, all mods: one pixel of 921,600 differs in the view without a wall, the same pixel each time; cause not found.
- Pictures with Opal Shaders and our own shadow pack: shadows of mobs and chests behind walls are the same with Anvil off and on, 0 of 921,600 pixels in five of six runs. The first run, with Anvil off, differs from all others by 5066 pixels at the horizon. With the pack off: 0 pixels, and the mobs are hidden.
- Startup work, all mods, compared with the game's own: 713,972 shape caches, 8224 needed models, the grouping and parts of 511,245 multipart states: 0 wrong. The pictures are the same after a resource reload.
- Particle corners: at most 0.000004 blocks from where JOML puts them.

## Not measured

- A moving camera. A hidden mob is checked again after 50 to 81 ms, so one that comes around a corner can appear a few frames late.
- Large worlds, many players, and long play.
- Mods of other authors.

## Seen while measuring, not caused by Anvil

Two all-mods client runs, one with Anvil off and one with it on, were disconnected while joining: a null pointer in Forge's `ChannelListManager.updateFrom`. The mods' channel names
take 1086 bytes, over Forge's `general.channelListLimit` of 1024. Forge normally raises the limit to what is registered; its counter is not safe when mods
register in parallel, which is the likely reason that it happens only now and then. A higher `channelListLimit` in Forge's common config avoids it; `bench/client.py` sets one.
