# Architecture

## Layout

```
common/                      plain Java, no Minecraft or Forge import
  config/Switches            the list of switches, and what one start of the game uses
  config/About               what the config file says about each switch
forge-<version>/             everything that depends on one Minecraft version and loader
  config/ForgeConfig         the switches as a Forge config, config/anvil-common.toml
  config/ConfigScreen        opened with "Config" in Forge's list of mods
  config/NotNeeded           switches this version has no use for
  config/MixinPlugin         applies a mixin only when its switch is on
  memory/ logic/ culling/ startup/ worldgen/   helpers and the interfaces the mixins add to game classes
  mixin/<module>/<switch>/   the mixins; the package names the switch
  resources/anvil.<module>.mixins.json   one per module: memory, logic, culling, network, startup, worldgen
  src/dev/                   self test and benchmarks, compiled only with -PdevTools, never in the jar
bench/                       scripts that run and compare
```

## Optimizations

| Switch | Side | What changes |
|---|---|---|
| `memory.state_tables` | both | A state with several properties finds its neighbor by position in the state list; the per-state neighbor tables are not built |
| `memory.face_cache` | both | Equal "which faces are sturdy" arrays are one array |
| `memory.quads` | client | Equal quads and equal quad lists are shared while models bake; the tables are dropped afterwards |
| `memory.identifiers` | both | Namespaces are shared always, paths while resources load |
| `memory.unbaked_models` | client | The models as read from the files are dropped once they are baked; Forge keeps them until the next resource load |
| `logic.entity_lookup` | both | Movement tests only the entities that can block it; small areas look up their sections directly |
| `logic.block_collision` | both | Each chunk section is read once per search and air is skipped before its shape is looked up; the mover's own shape is made only when a block that is not a full cube is met |
| `logic.cube_shapes` | both | A full block's collision shape is three numbers with its own arithmetic, not a general shape with lists of edges |
| `logic.block_effects` | both | When a move passes through nothing but air, the walk from block to block for fire, cobwebs, portals and the like is skipped |
| `logic.wall_check` | both | "Is the head inside a block" is a plain loop instead of a stream, for every mob every tick |
| `logic.chunk_lookup` | server | The server remembers up to 1024 chunks it has just looked up instead of 4, and forgets them when the game forgets its own. Chunks that only these lookups keep loaded go the game's way |
| `logic.entity_tracking` | server | Who is shown which mob: no stream is built to learn that nobody rides on it, and mobs nobody sees and that are too far away are settled first |
| `logic.redstone_wire` | server | How strong a wire should be: the same blocks in the same order, read from the chunk section kept from the last one; air and other wires are not asked for power |
| `logic.resting_items` | both | A dropped item that lies still keeps what the blocks around it answered, until one of the chunk sections there changes |
| `logic.resting_orbs` | both | The same for experience orbs. Both share the mixins in `logic.resting`, applied while one of the two is on |
| `logic.poi_search` | server | The sections of a chunk that hold points of interest are remembered |
| `logic.hopper_sleep` | server | An idle hopper repeats its search only after something it can reach has changed |
| `logic.scheduled_ticks` | server | Block and fluid ticks: chunks are not scanned until the earliest tick is due |
| `logic.random_ticks` | server | The same random positions, without building an object for blocks that do nothing |
| `logic.fluid_spread` | server | The search for a drop does not walk ways longer than the best one found |
| `logic.path_types` | server | What a block does to the places beside it is remembered next to the game's own path type cache, instead of asking 24 neighbors for every step |
| `logic.brain` | server | Behaviors and memories are walked as arrays, in the order of the game's nested maps |
| `logic.line_of_sight` | both | Seeing is a yes or no: air is skipped, no hit result is built, each chunk section is read once |
| `logic.nearest_target` | server | A candidate farther away than the best so far is not tested; the nearby-mob sensor measures each distance once |
| `logic.explosions` | server | Each block is looked up once per explosion; entities of one class in the same place are exposed once |
| `logic.light_spread` | both | Light spreads in the game's own order, but stays in a chunk section or follows a link to the next one instead of finding it again for every block |
| `logic.light_storage` | both | After a light update only the changed chunk columns are copied, not the table of all light data |
| `logic.light_sources` | both | Finding where the sky ends in a new chunk skips the shape comparison for blocks without a light shape |
| `culling.entities` | client | Entities are not drawn when a layer of solid blocks covers every part of them. A hole of any size shows what is behind it |
| `culling.block_entities` | client | The same for chests, signs, heads and other block entities |
| `culling.gui_batching` | client | GUI vertex buffers are mapped once per frame, bound textures are not bound again |
| `culling.particle_batching` | client | A particle is rotated once instead of four times and written straight to a buffer that is kept |
| `culling.vertex_writing` | client | Vertices are written through one view of the buffer; the game asks for permission again for every number. The corners of a mob's box are moved once each, and its 24 vertices are written together |
| `culling.terrain_blocks` | client | Building a chunk section's mesh reads each block once and remembers it |
| `culling.terrain_light` | client | The light and shade of blocks around a section are remembered in a flat table instead of a list of the last 100 |
| `culling.visibility_graph` | client | What can be seen through a section is filled a row of 16 blocks at a time |
| `culling.quad_sorting` | client | Translucent surfaces are sorted as plain numbers and their order is written surface by surface |
| `culling.terrain_draws` | client | A section mesh keeps what is drawn of it and where that lies in the big vertex buffers in one small array, instead of being looked up for every layer in every frame; all sections share one matrix |
| `culling.biome_colors` | client | Blended grass, leaf and water colors reuse the biomes just looked up for the block next to it |
| `culling.quad_hashes` | client | From 26.4 on: terrain looks up every block face by its content; a face keeps its hash instead of working it out each time |
| `network.compression` | both | Packets are compressed from one pooled buffer into another without a copy |
| `network.poi_saving` | server | Points of interest are encoded for saving on a worker thread |
| `startup.model_dependencies` | client | Each model is asked once which models it needs, not once per block state |
| `startup.multipart_models` | client | Which parts a state shows is looked up by property value; states that show the same parts share one model |
| `startup.shape_cache` | both | States with the same shapes share one set of shape facts; the game works these out at startup and at every world open |
| `worldgen.noise` | server | Perlin noise reads its gradients from one flat table and skips octaves that do not exist |
| `worldgen.end_islands` | server | Which places hold an End island is remembered; the game works 625 of them out again for every point |
| `worldgen.terrain_fill` | server | Between the corners of a terrain cell only the values that are read are worked out, and a cell that is all one side of the surface is filled at once |
| `worldgen.function_hashes` | server | The parts of the terrain formula keep their hash; the game walks the whole formula for each lookup |
| `worldgen.surface_rules` | server | The surface rules become one tree in which equal conditions are asked once per block or column; the biome lookup remembers its corners |
| `worldgen.biome_search` | server | The biome search reads its bounds from flat arrays and stops at the first one that is too far |
| `worldgen.block_writes` | server | Setting a block in a chunk being made updates its height maps without walking two sets; a fluid state remembers whether it is empty |
| `worldgen.chunk_lookup` | server | A region being generated remembers its neighbor chunks, and that the game has not replaced them, instead of asking the future for every block |

## Hopper sleeping

A hopper that moved nothing twice in a row notes a counter for each block column it can reach
(its own, its target, and the other half of a double chest). Chunks count up on every block change, block entity change, and container
`setChanged`, and on load and unload. A reload of data packs wakes it too. While the counters stand still and no item entity or container entity is in the chunk sections around
it, the hopper skips the search. Cooldown and tick time are still updated every tick, so timing is as in vanilla.

It never sleeps next to a container from another mod, a powered hopper is left alone, and a modded hopper class is not touched.

## Things that lie still

An item or orb keeps three answers of the blocks around it: is the box free, what does it collide with, what does it stand on. Each holds while the box is the same and a counter in every chunk section around it stands still.
The counter goes up on every block written through the section. Boxes near a block with a collision method of its own (powder snow, scaffolding, fluids), a block entity or a dynamic shape are never remembered. Entities and the world border are asked every time.

## Switches

Forge's own config, `config/anvil-common.toml`: one section per module, one line per switch, all on by default, with a comment that says what it does.
The screen behind "Config" in Forge's list of mods changes the same file. A restart applies a change, because the switches decide which mixins are applied.
Forge reads its configs after that, so `MixinPlugin` reads the file once by itself at the start, with the reader Forge uses. Forge writes it.
With a switch off none of its mixins are applied: the game class is untouched.

## Adding a Minecraft version

`common/` stays as it is. A new folder `<loader>-<version>/` gets its own copy of the mixins and helpers, because mixins name exact
methods and those move between versions. A switch the game does not need, or not yet, is left out of that version's mixin files and named in its
`NotNeeded`, so it is not in that version's config; its name stays in the common list. Mixins are `required`, so a renamed target stops the start with an error instead of silently doing nothing.

What moved so far (`bench/Hooks.java` compares every hook with a newer game jar):

| Version | What differs in Anvil |
|---|---|
| 26.2 | The GUI maps its vertex buffer once by itself, so `culling.gui_batching` only skips binding textures again; the same for particles, which keep the single rotation. Entity culling hooks `LevelExtractor` |
| 26.3 | The game does the work of `worldgen.noise`, `worldgen.terrain_fill`, `worldgen.function_hashes` and `worldgen.chunk_lookup` by itself, and shares the matrix of all terrain sections. Surface rules are rewritten for its material rules. Hoppers wake after a reload by the recipes instead of the fuel list, which is gone |
| 26.4 | The game stores the biome of every block, so `worldgen.surface_rules` only shares equal conditions. The debug world stores its blocks, so nothing makes an exception for it. Terrain is written by `SectionBufferBuilder`, which `culling.vertex_writing` does not hook; its table of block faces is new, and so is `culling.quad_hashes` |
| 26.4.1 | Forge dropped its brain builder; nothing else differs from 26.4 |

## What vanilla 26.1.2 already does

Checked in its source, so Anvil does not repeat it:

- Entities and block entities outside the view are already skipped (frustum), and those in hidden chunk sections too.
- Random ticks already skip chunk sections with nothing to tick.
- Chunk NBT is already encoded, decoded, compressed and decompressed on worker threads. Only the copy of a chunk before saving is made on the server thread,
  and it has to be: the chunk keeps changing. Points of interest were the exception (`network.poi_saving`).
- Incoming compressed packets already inflate into pooled buffers.
- GUI elements are already sorted and merged by texture, text included. Particles are already one draw per texture.
- Vertex positions, materials and the parts of multipart models are already shared between models.
