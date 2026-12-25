# Benchmarks

Forge 26.1.2, measured 2026-12-23 and 2026-12-24 on one PC (i7-8700K). Other programs were running, so whole-tick and whole-frame times move by a third
between equal runs; the numbers per operation and the paired ones do not. "All mods" is all 38 ItMeCasey mods, the newest releases on the evening of 2026-12-23, none left out.

## How to run

| Command | What it does |
|---|---|
| `bash bench/world.sh` | A seeded machine world (farms, hoppers, furnaces, fluids, redstone) for 1200 ticks: twice with Anvil off, once on. Every block and container must match |
| `bash bench/compare.sh vanilla\|allmods 2` | Server: tick time, time per operation, heap; off and on in turn |
| `bash bench/clients.sh vanilla\|allmods 2` | Client: frame time in seven views, heap, and a pixel comparison of the pictures |
| `python bench/client.py shadows JAR on [no-pack]` | A shader mod's jar with our own small pack: mobs behind walls, only their shadows in view |
| `python bench/server.py run vanilla logic.hopper_sleep` | Only the named switches on |
| `bash bench/gen.sh` | World generation: every block, biome and height of fixed places in all three dimensions, off, off and on |
| `python bench/server.py gen off` | Time per new chunk; `gensteps` times setting up, filling and surface alone on one thread |
| `python bench/server.py players on allmods` | 20 simulated players in a normal world; `redstone` is wires, then wires with dropped items and orbs |
| `python bench/client.py fly allmods on` | Flying over new land, over known land, and turning; needs the world of `players` |
| `no-NAMES` instead of `on` | Everything on except the named switches |
| `python bench/buildpc.py server players on allmods` | The same on the build PC; `sync` first, `fetch` the results, and hold that PC while it runs |
| `ANVIL_QUICK=move python bench/server.py run vanilla on` | Moving against blocks and through air, and the tick, in a short run |
| `python bench/hot.py RUN.jfr THREAD [METHOD]` | Hot methods of one thread, and what makes its garbage |
| `python bench/histogram.py A B` | Which classes take more or less heap |
| `python bench/profile.py results/<run>/run.jfr` | Share of the server tick per system |
| `python bench/startup.py results/<run>/run.jfr` | Where the startup time goes |
| `ANVIL_CHECK=1 python bench/client.py run allmods on` | Startup work against the game's own, each step timed both ways, and a resource reload |

Self test: `MOD_SELFTEST=1 ./gradlew runServer -PdevTools`, or `ANVIL_SELFTEST=1` with other mods in `run/mods` (their release jars stop on the first name). Rules: one PC, one run at a time, off and on in turn.

## Newer versions

Measured on 2026-12-24 on the build PC with nothing else running, one run each, vanilla plus Anvil, so they do not compare with the numbers below. Times are off → on.

| | 26.2 | 26.3 | 26.4 | 26.4.1 |
|---|---|---|---|---|
| Server tick, mean | 15.8 → 9.0 ms | 13.4 → 8.1 ms | 13.8 → 8.4 ms | 13.5 → 7.9 ms |
| Server tick, slowest 1% | 19.8 → 12.5 ms | 18.2 → 11.2 ms | 16.3 → 12.2 ms | 16.2 → 10.7 ms |
| Overworld, filling a chunk | 13.7 → 11.0 ms | 7.5 → 7.8 ms | 5.2 → 5.4 ms | 5.2 → 5.3 ms |
| Overworld, surface | 5.1 → 4.1 ms | 6.1 → 6.0 ms | 6.7 → 5.8 ms | 7.2 → 6.0 ms |
| Nether, surface | 8.0 → 5.3 ms | 7.4 → 5.3 ms | 3.0 → 2.4 ms | 2.9 → 2.3 ms |
| Building one terrain mesh | 3.6 → 2.5 ms | 3.8 → 2.7 ms | 3.5 → 2.5 ms | 3.7 → 2.7 ms |
| Sorting 1000 surfaces | 61 → 37 us | 61 → 46 us | 59 → 36 us | 62 → 67 us |

From 26.3 on the game fills chunks faster by itself: it keeps noise corners per column, sets up the terrain formula once and looks chunks up directly. That was the work of `worldgen.noise`, `worldgen.terrain_fill`, `worldgen.function_hashes` and `worldgen.chunk_lookup`, so those four switches are not in 26.3 and newer.
In 26.4 filling is timed together with the formula. Terrain there is written by a class of its own (`SectionBufferBuilder`), so `culling.vertex_writing` only helps mobs, chests and other things drawn each frame.

`culling.quad_hashes` alone, building one terrain mesh with the other drawing switches on, on the busy PC (the table above was made before it): 4.95 → 4.76 ms on 26.4 and 5.37 → 4.92 ms on 26.4.1, 4 and 8%. Without Anvil the lookup it speeds up is 9% of the time of a mesh. Tried and left out: asking by reference first, 3% slower to 4% faster; a third of the faces are new objects, and fluids make new ones each time.

The sorting code is the same in all four, in the game and in Anvil; why 26.4.1 gained nothing in its one run is not known.

Pictures, off against on, in every version: six of seven views have 0 of 921,600 pixels different; name tags and signs 66 to 76, a mob that moves.

Single operations, from the self test on the busy PC, ns off → on:

| | 26.2 | 26.3 | 26.4 | 26.4.1 |
|---|---|---|---|---|
| End islands | 20309 → 7990 | 20440 → 9506 | 23817 → 9882 | 11984 → 4794 |
| Biome search | 29640 → 13683 | 29690 → 14041 | 32535 → 14209 | 17188 → 8485 |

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
| Server tick, vanilla, all switches with movement, short runs (four each) | 18.8 to 26.6 ms | 11.1 to 13.8 ms |
| Server tick, all mods, all switches with movement (two each) | 16.7 and 16.0 ms | 9.3 and 14.3 ms |
| New chunk, Overworld, processor time (all runs) | 124 to 139 ms | 88 to 119 ms |
| New chunk, Nether, processor time | 62 to 77 ms | 41 to 47 ms |
| New chunk, End, processor time | 18 to 26 ms | 13 to 15 ms |
| Server heap, vanilla | 216 MB | 219 MB |
| Server heap, all mods | 505 MB | 398 MB |
| Client heap, vanilla | 270 and 273 MB | 269 and 267 MB |
| Client heap, all mods | 664 and 665 MB | 488 and 489 MB |
| Client start to title screen, all mods | 163 and 171 s | 69 and 52 s |
| Client start to title screen, vanilla | 53 and 39 s | 41 and 36 s |
| Client frame, all mods, mobs behind a wall | 16.6 and 22.4 ms | 1.4 and 3.2 ms |
| the same with the new cover test, one run each | 12.6 ms | 1.1 ms; wall with holes 11.6 and 3.2 ms; from the side 12.9 and 1.5 ms |
| the same, wall with holes | 16.1 and 21.1 ms | 3.4 and 7.8 ms |
| the same, from the side | 13.6 and 20.7 ms | 0.9 and 2.2 ms |
| the same, no wall, before the vertex switches | 15.2 and 21.3 ms | 14.3 and 20.8 ms |
| Client frame, 867 mobs in view, vanilla (paired) | 12.2 and 17.1 ms | 5.0 and 7.2 ms |
| the same, all mods | 12.4 ms | 5.1 ms |
| Client frame, 200 name tags and signs, vanilla (paired) | 30.9 and 34.0 ms | 17.7 and 19.4 ms |
| the same, all mods | 22.3 ms | 12.4 ms |
| Client frame, 16,384 particles, vanilla (paired) | 10.8 and 11.9 ms | 7.3 and 7.9 ms |
| the same, all mods | 7.7 ms | 5.0 ms |
| Client frame, creative inventory (paired) | 1.70 and 2.36 ms | 1.69 and 2.35 ms |
| Mesh of one chunk section, vanilla | 5.6 and 6.9 ms | 4.3 and 4.5 ms |
| the same, all mods | 4.7 ms | 3.3 ms |

The first all-mods tick measurement (18.3 to 19.5 ms off, 14.8 and 20.5 ms on) showed no proven gain. The latest one, with all switches, does: both runs with Anvil on are 5 to 6 ms faster than both without.
The PC was busy in all of them, so it still has to be measured on a quiet one.

**Start times are from a development client on a busy PC**, so the seconds are rough. All launches that evening: 80 to 171 s off, 47 to 87 s on. In each of the three pairs run back to back, on was faster (92 and 61 s, 163 and 69 s, 171 and 52 s).
In vanilla the difference is within what two equal runs differ by.

The server scene is 400 crowded animals and villagers, 2048 hoppers and 1024 furnaces.
Nearly all of the all-mods memory comes from one block with 479,232 states (`techlights:tech_bar`). A pack without such a block gains a few MB.
In vanilla the saving (3 to 5 MB) is about what loading the mixins costs.

### On the build PC

Another machine (i7-4790K, GeForce GT 1030, 24 GB, Windows 10) with nothing else running. Its numbers compare only with each other. All 38 mods, two runs each, December 24, 2026.

| | Off | On |
|---|---|---|
| Server tick | 13.1 and 13.4 ms | 8.1 and 7.7 ms |
| the same, slowest 1% | 18.2 and 18.0 ms | 11.9 and 10.6 ms |
| Client frame, mobs behind a wall | 11.5 and 10.7 ms | 1.4 and 1.0 ms |
| Client frame, 867 mobs in view | 10.7 and 10.2 ms | 4.8 and 4.6 ms |
| Client frame, 200 name tags and signs | 18.7 and 18.2 ms | 11.5 and 11.4 ms |
| Client frame, 16,384 particles | 7.0 and 6.9 ms | 4.2 and 4.0 ms |
| Mesh of one chunk section | 3.56 and 3.51 ms | 2.62 and 2.72 ms |
| Client heap | 456 and 458 MB | 396 and 394 MB |
| Server heap | 335 and 335 MB | 320 and 320 MB |
| Client start to title screen | 26.8 and 27.4 s | 24.7 and 24.7 s |

The memory gain is smaller than in the table above because TechLights 2026.12.9 no longer has the block with 479,232 states.

Scenes with every switch on, before the last seven were written (they show where the time went): 20 players 53.2 and 55.1 ms per tick, redstone 10.6 and 10.4 ms, redstone with drops 15.8 and 16.1 ms.
With all 51: 50.0 and 49.8 ms, 7.9 and 7.7 ms, 12.1 and 11.9 ms. While flying 30 blocks per second over new land only about half of it arrives in time; generating it is the limit, not drawing.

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
| the same, with the mover's shape made only when needed | 2504 ns | 1592 ns | per walking step, together with `logic.cube_shapes` |
| `logic.cube_shapes` | 3771 to 3981 ns | 2362 ns | per walking step against blocks with only this switch on; with all of them 1327 to 1459 ns |
| `logic.block_effects` | 842 to 875 ns | 401 ns | per walking step; standing: 536 to 572 ns, 281 ns |
| `logic.wall_check` | 169 to 173 ns | 111 to 120 ns | per mob per tick. **Small** |
| `logic.chunk_lookup` | 8.0 and 7.9 ms | 7.3 and 7.3 ms | server tick of the redstone scene, build PC; with drops 12.3 and 12.1 ms off, 11.4 and 11.5 ms on. With 20 players 49.8 and 51.6 ms off, 50.8 and 49.4 ms on: **lost in noise**, though its share of the tick falls from 11% to 5% |
| `logic.entity_tracking` | 57.4 and 53.6 ms | 50.0 and 49.8 ms | server tick with 20 players, build PC |
| `logic.redstone_wire` | 10.7 and 10.4 ms | 7.9 and 7.7 ms | server tick of the redstone scene, build PC. The two switches below are off and on with it, but nothing lies around there |
| `logic.resting_items` | 12.3 ms | 12.1 and 11.9 ms | server tick with 1500 items and 500 orbs, build PC, one run off. **Lost in noise** |
| `logic.resting_orbs` | 13.0 ms | 12.1 and 11.9 ms | the same scene, one run off |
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
| the same, nothing covered | | 0.05 ms | cost of checking, per frame; behind a wall 0.01 ms, wall with holes 0.2 to 0.3 ms |
| `culling.particle_batching` | 7.12 and 7.73 ms | 6.16 and 6.86 ms | 11 to 14% less with 16,384 particles, alternating frames; 8 and 14% with all mods |
| `culling.gui_batching` | 0.816 and 2.678 ms | 0.817 and 2.644 ms | **no gain**, creative inventory, alternating frames |
| `culling.vertex_writing` | 87 us | 28 us | mob models, per 1000 vertices, only this switch on |
| the same, frames | 11.9 ms | 4.8 ms | mobs in view; name tags and signs: 23.1 ms, 12.8 ms; particles: 6.7 ms, 6.8 ms, **no gain** beyond `culling.particle_batching` |
| `culling.terrain_blocks` | 6.34 ms | 5.28 ms | mesh of one section, only this switch on |
| `culling.terrain_light` | 7.62 ms | 6.46 ms | the same |
| `culling.visibility_graph` | 3.97 ms | 3.92 ms | the same: **1%** |
| `culling.quad_sorting` | 118 to 201 us | 41 to 56 us | sorting 1000 surfaces. **Lost in noise** for a whole frame |
| `culling.terrain_draws` | 27 to 30% (turning), 30 to 33% (flying) | 14 to 21%, 18 to 22% | of the render thread, build PC, three runs each. Frame while flying over known land: 3.52, 3.89 and 3.81 ms off, 3.36, 3.75 and 3.78 ms on. Turning and new land: **no gain** in frame time, the graphics card is the limit there |
| `culling.biome_colors` | 5.4 to 6.9 us | 1.9 to 2.4 us | blending one block. About 10% of the mesh threads before; **no gain** in frame time |
| `network.compression` | 2472 and 60,472 bytes | 600 and 984 bytes | garbage per packet of 2 and 60 KB; **no faster** |
| `network.poi_saving` | 41.9 to 72.8 us | 17.5 to 19.9 us | server thread time per saved chunk |
| `startup.model_dependencies` | 49.9 to 64.6 s | 0.09 s | all mods, busy PC; runs beside the next row, so do not add them |
| `startup.multipart_models` | 22.1 to 36.7 s | 0.7 s | the same; 511,245 states share 24,779 models |
| `startup.shape_cache` | 4.6 to 4.8 s | 1.6 to 2.0 s | all mods, at startup and at every world open; 713,972 states share 20,966 caches |
| all `worldgen` switches | 37.8 and 41.0 ms | 23.7 and 33.0 ms | setting up, filling and surface of one Overworld chunk, processor time of one thread; Nether 17.8 and 22.2 ms, 9.3 and 14.3 ms; End 6.2 and 8.1 ms, 2.7 and 4.6 ms. The second run with it on shared the PC with a game client |
| `worldgen.noise` | 253 to 351 ns | 205 to 223 ns | per noise value. **Lost in noise** for a whole chunk |
| `worldgen.end_islands` | 17.0 to 18.6 us | 6.4 to 7.6 us | per point in the End |
| `worldgen.terrain_fill` | 23.2 to 25.7 ms | 24.6 ms | filling an Overworld chunk with only this switch on: **no gain** alone |
| `worldgen.function_hashes` | 4.3 to 4.8 ms | 4.0 ms | setting up the terrain formula, per Overworld chunk with only this switch on: **within noise** |
| `worldgen.surface_rules` | 10.3 to 10.5 ms | 7.8 ms | surface of an Overworld chunk; Nether 14.4 to 17.1 ms, 9.8 ms |
| `worldgen.biome_search` | 15.1 to 23.8 us | 8.9 to 11.1 us | per search |
| `worldgen.block_writes` | 23.2 to 25.7 ms | 29.5 ms | filling an Overworld chunk with only this switch on: **no gain** seen |
| `worldgen.chunk_lookup` | 39.7 and 40.6 ms | 40.6 and 39.9 ms | per new Overworld chunk, build PC: **no gain** seen, also none in the Nether and the End |
| the three `startup` switches together | 549 to 551 MB | 529 to 530 MB | client heap, all mods |

The rows from `logic.path_types` to `logic.explosions` are the range of four short runs each way (`ANVIL_QUICK=1 python bench/server.py run vanilla on`).

The `light` rows are times on the light thread (server) or the render thread (client), the game's own classes and the live ones in the same launch, with only that switch on
(`ANVIL_QUICK=light python bench/server.py run vanilla logic.light_spread`; `ANVIL_QUICK=light_pairs` for the small ones). The test world is made up: hills, caves, water, trees, lava and lamps.

"Paired" frames switch the optimization on and off every other frame of one launch, so they compare well on a busy PC; the milliseconds of two launches do not.
Most of the gain in frames has one cause: with Java 25 the library that writes to graphics memory asks for permission again for every number written.

Tried and taken out: remembering 256 loaded chunks behind the game's last 4 (66 ns off, 48 ns on, no difference in the tick). Copying and writing chunks for saving and sending was measured (0.47 to 0.92 ms, 0.21 to 0.54 ms, 0.02 to 0.04 ms) and left alone.

Tried and taken out: a search for a new chunk's light blocks without creating a position per block (118 to 129 us off, 125 to 147 us on). Also a shortcut for the flag checks of `GoalSelector`. It was slower (316 to 569 ns off, 335 to 615 ns on).

World generation was measured on a busy PC. A new chunk also needs caves, features, structures and light, which Anvil leaves alone, so a whole chunk gains less than its three heavy steps.
With one switch on, `gensteps` shows a clear gain only for the surface rules; the filling gets faster with all of them together.
Elapsed time moves too much to trust: 79 and 48 ms in one pair for the Overworld, 94 and 103 ms in another.

Tried and taken out: a faster simplex noise (75.6 ns off, 83.8 ns on).

## Text in the world

Not built, because the game already does it: the glyphs of 200 name tags use one render type from the first to the last, so they go out together.

## Same behavior

- Self test, 47 checks, no failures, alone and with all 38 mods: 475,586 state changes, 1224 entity and 13,648 block collision searches, 300 point of interest searches,
  5532 scheduled ticks in order, 400 packets byte for byte, seven ways to wake a hopper, points of interest read back from disk.
- Mobs and explosions: 38,736 path types, 20,000 looks, 400 target searches, 64,459 behavior steps in order, 277,716 exploded blocks in order, 4000 exposures, 2287 pushes: 0 wrong.
- Movement: 200,000 full blocks asked every question a collision, a look or a join can ask; 60,000 ways through air; 140,000 heads in and around eleven kinds of blocks: 0 wrong.
- Drawing, in the game: 64,384 vertices of 416 mob models byte for byte, 112 vertex formats and modes, 4000 visibility graphs, 300 sorted meshes, 98 chunk sections with 1,128,206 vertices: 0 wrong, also with all mods.
- Covered or not: 9600 boxes behind walls with holes and loose blocks. 8588 counted as covered, and none of 300 lines into each of them got through, with the eye moved as far as view bobbing moves it.
- Light: 360 rounds of changes in three made-up worlds and the loaded level, 1,197,092 steps: every light value, every section reported to players and every step count the same as the game's own engine.
- World generation: 963 hashes of terrain, biomes, heights, features and caves in three dimensions are the same with Anvil off and on, in vanilla and with all 38 mods, and with a surface rule Anvil does not know. Features are made one chunk at a time for this, because the game itself is not repeatable when neighbors race.
- `bench/world.sh`: Anvil on equals off, and off equals off. A chain of TNT is part of it, and every light value is in the comparison. So are wires that switch, and place, speed and age of 886 items and 200 orbs while the ground under them goes, moves and fills with water.
- Loaded chunks: 90,000 lookups while chunks far away come and go, against the chunk map: 0 wrong.
- Wires: 20,925 among 901 kinds of power source, other mods' too. Things that lie still: 15,454 remembered answers next to a new search. Who is shown: 694,400 questions with one player all over the map. 0 wrong.
- In the game, all mods: places of 4500 meshes and 10,164 finished answers against the game's tables, 40,000 blended biome colors (252 different ones): 0 wrong.
- Pictures (a pixel counts when it differs by more than 8 of 255), vanilla: behind a wall, wall with holes, from the side, no wall, inventory, and a view of snouts, a horse's nose, a marker armor stand and see-through text that reach past a wall: 0 of 921,600 pixels differ. Name tags and signs: 61 to 101 pixels, against 84 between two runs with Anvil off (a mob that moves).
- Pictures, all mods: the same five views: 0 of 921,600 pixels differ. Name tags and signs vary at letter edges from run to run: 418 to 3591 pixels off against on, 1434 off against off. The view of what reaches past a wall: 6 pixels, at the letters.
- One pixel in the view without a wall differs now and then. It is not Anvil: it also changes between two runs with Anvil off.
- All mods, the latest runs: 0 pixels in four views. In the inventory two starter books can be in swapped slots: each mod gives its book in the order the mods started, which differs from run to run.
- Pictures with Opal Shaders and all 51 switches: 0 of 921,600 pixels against two of three runs; the odd one, 674 pixels at the horizon, was made with Anvil off.
- Pictures with Opal Shaders and our own shadow pack: shadows of mobs and chests behind walls are the same with Anvil off and on, 0 of 921,600 pixels in five of six runs. The first run, with Anvil off, differs from all others by 5066 pixels at the horizon. Run again with the vertex switches: 0 pixels. With the pack off: 0 pixels, and the mobs are hidden.
- Startup work, all mods, compared with the game's own: 713,972 shape caches, 8224 needed models, the grouping and parts of 511,245 multipart states: 0 wrong. The pictures are the same after a resource reload.
- Particle corners: at most 0.000004 blocks from where JOML puts them.

## Looked at and left alone

Recipe lookups, all 38 mods (2583 crafting recipes), build PC, two runs of `python bench/server.py recipes on allmods`. The game remembers the last recipe of a furnace, but not that there is none.

| | Time |
|---|---|
| 1024 lit furnaces, empty | 0.25 and 0.28 ms per tick |
| the same, smelting | 0.32 and 0.32 ms per tick |
| the same, stuck on an item without a recipe | 2.29 and 2.33 ms per tick |
| Shift click that makes 64 crafting tables | 5.5 and 5.5 ms, once |
| Shift click that makes 37 pickaxes | 3.8 and 4.1 ms, once |
| One item put in that matches nothing | 0.07 and 0.08 ms, once |

## Not measured

- A moving camera. A hidden mob is checked again after 50 to 81 ms, so one that comes around a corner can appear a few frames late.
- Large worlds and long play.
- Mods of other authors.

## Found by review

A second pair of eyes went through all switches on 2026-12-24. Fixed. The checks for them fail on the old code, except that the endless search was not run there and the leak has none:
an endless search for areas as large as the world, a crash with mod entities that name client classes, hoppers that slept through a furnace slot set by command
and through a reload, path dangers set without telling clients, a memory leak of the particle buffer, and hidden things that could be seen: dragon head snouts, horse noses, see-through text,
mobs behind a slanted slit, models that lie down or fall over, and things that only show at the top of a step with view bobbing on.

## Seen while measuring, not caused by Anvil

Two all-mods client runs, one with Anvil off and one with it on, were disconnected while joining: a null pointer in Forge's `ChannelListManager.updateFrom`. The mods' channel names
take 1086 bytes, over Forge's `general.channelListLimit` of 1024. Forge normally raises the limit to what is registered; its counter is not safe when mods
register in parallel, which is the likely reason that it happens only now and then. A higher `channelListLimit` in Forge's common config avoids it; `bench/client.py` sets one.
