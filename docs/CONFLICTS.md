# Conflicts and risks

If a mod clashes, turn the switch off; with it off the classes in that row are untouched.

Risk: **low** = adds a field or a check. **Medium** = replaces the result of a method. **High** = replaces a method body, so another mixin into the same method can fail or be skipped.

| Switch | Vanilla classes hooked | How | Risk | What could go wrong |
|---|---|---|---|---|
| `memory.state_tables` | `StateHolder.setValueInternal`, `StateDefinition.createMultiPropertyStates` | body replaced; table building skipped | High | A mod that reads `StateHolder.neighbors` or builds states itself. Another state-table mod (FerriteCore) does the same job: use one |
| `memory.face_cache` | `BlockBehaviour$BlockStateBase$Cache` constructor | array swapped | Low | A mod that writes into `faceSturdy` would change it for other blocks |
| `memory.quads` | `QuadCollection$Builder`, `ModelBakery.bakeModels` | argument and result swapped | Low | A model mod that tells two equal quads apart by reference |
| `memory.identifiers` | `Identifier` constructor, `SimpleReloadInstance.startTasks` | strings swapped | Low | None known |
| `memory.unbaked_models` | `ModelManager.apply`, `ModelBakery` (three fields, `bakeModels`) | fields cleared after the last model event | Medium | A mod that bakes again with the same bakery later. Baking again stops with an error that names this switch; asking the old bakery for one model fails with a null pointer |
| `logic.entity_lookup` | `Level.getEntityCollisions` (added over the interface default), `EntitySectionStorage.forEachAccessibleNonEmptySection`, `EntitySection.add/remove`, `LevelEntityGetterAdapter` | result replaced | Medium | A mod that uses a mixin to make `Entity.canBeCollidedWith` itself return true. Overriding it in a mod's own entity class is fine and is detected |
| `logic.block_collision` | `BlockCollisions.computeNext` | body replaced | High | Another collision mod (Lithium-like). Plain chunks are read by section, so a mixin into `LevelChunk.getBlockState` is not seen here |
| `logic.cube_shapes` | `VoxelShape.move` for `Shapes.block()` | result replaced | Medium | A mod that expects a moved full block to be an `ArrayVoxelShape`, or a mixin on `VoxelShape.collide` that should see full blocks |
| `logic.block_effects` | `Entity.checkInsideBlocks` (the inner one), `Entity$Movement`, `InsideBlockEffectApplier$StepBasedCollector.flushStep` | body skipped in air | Medium | A mod that uses a mixin to give air an effect in `entityInside`, or that counts visited blocks |
| `logic.wall_check` | `Entity.isInWall` | body skipped | Medium | A mixin on the lambda inside `isInWall`. One on the end of the method can be skipped too. An override still works |
| `logic.chunk_lookup` | `ServerChunkCache.getChunk`, `getChunkNow`, `clearCache` | early return | Low | A mixin on the start of `getChunk` that hands out other chunks. The debug profiler counts fewer `getChunk` calls |
| `logic.entity_tracking` | `ChunkMap$TrackedEntity.updatePlayer`, `getEffectiveRange` | early return, call wrapped | Medium | A mod that wants to show a mob from further away than its range: a mixin inside `updatePlayer` is skipped for mobs nobody sees yet; one on `getEffectiveRange` still works |
| `logic.redstone_wire` | `DefaultRedstoneWireEvaluator.calculateTargetStrength` | body skipped | Medium | Mods that replace the wire logic (Alternate Current-like): turn one off. Blocks of other mods are asked as always; a wire block or evaluator of another class keeps the game's way |
| `logic.resting_items`, `logic.resting_orbs` | `Entity.collectColliders`, `checkSupportingBlock`, `ItemEntity.tick`, `ExperienceOrb.tick`, `LevelChunkSection.setBlockState`, `read` | calls wrapped, counter added | Medium | A mod that writes blocks straight into a section's container, or a block whose collision changes without a block change and that does not say so (`dynamicShape`). Blocks with their own collision method are never remembered |
| `logic.poi_search` | `PoiManager.getInChunk/getInSquare`, `SectionStorage.getOrCreate/unpackChunk` | result replaced | Medium | A mod that puts sections into the storage map directly |
| `logic.hopper_sleep` | `HopperBlockEntity.pushItemsTick/setItem/removeItem`, `AbstractFurnaceBlockEntity.setItem`, `LevelChunk.setBlockState/setBlockEntity/removeBlockEntity/setLoaded`, `Level.blockEntityChanged`, `EntitySection.add/remove`, `EntitySectionStorage`, `LevelEntityGetterAdapter` | call wrapped | Medium | A mod that changes a vanilla container's items without calling `setChanged`. Such a change is not saved with the chunk either |
| `logic.scheduled_ticks` | `LevelTicks.sortContainersToTick/addContainer/updateContainerScheduling` | body replaced | High | Another tick scheduler mod |
| `logic.random_ticks` | `ServerLevel.tickChunk` (one call in it), `Level.randValue` | call wrapped | Medium | A mod that injects into the random tick loop inside `tickChunk` |
| `logic.fluid_spread` | `FlowingFluid.getSlopeDistance` (its own recursive call), `FlowingFluid$SpreadContext.getBlockState` | call wrapped | Low | None known; a fluid that overrides the method is not touched |
| `logic.path_types` | `WalkNodeEvaluator.checkNeighbourBlocks`, `ServerLevel.updatePOIOnBlockStateChange`, `PathTypeCache.compute`, `PathNavigationRegion`, `PathfindingContext` accessor; `getAdjacentBlockPathType` added to `Block` and `Fluid` with Forge's default | body skipped | Medium | A mod that uses a mixin on `checkNeighbourBlocks`. Blocks and fluids with their own `getAdjacentBlockPathType` are detected and asked every time, except one that gets it only as a default method of an interface of its mod: the method added to `Block` wins over that |
| `logic.brain` | `Brain.startEachNonRunningBehavior/getRunningBehaviors/forgetOutdatedMemories` | body skipped | Medium | A mod that edits a brain's behavior map directly instead of through `addActivity` or Forge's `BrainBuilder` |
| `logic.line_of_sight` | `LivingEntity.hasLineOfSight` | body skipped for the normal kind of look | Medium | A mod that uses a mixin on `Level.clip` or on the call to it to change what mobs see |
| `logic.nearest_target` | `ServerLevel.getNearestEntity` (added over the interface default), `NearestLivingEntitySensor.doTick` | result replaced | Low | A target filter with side effects: it is asked about fewer candidates |
| `logic.explosions` | `ServerExplosion.calculateExplodedPositions/getSeenPercent/hurtEntities`, `LevelChunk.setBlockState` | body skipped | High | Another explosion mod. Explosions with a mod's own damage rules are detected and their blocks are left to the game |
| `logic.light_spread` | `LightEngine.propagateIncreases/propagateDecreases`, interfaces on `LayerLightSectionStorage` and `SkyLightSectionStorage` | body skipped for the game's two engines | High | Another light engine mod, or a mixin on `propagateIncrease`, `propagateDecrease`, `getOpacity`, `shapeOccludes` or `getState`. Chunks of a mod's own class are asked for their blocks as in the game |
| `logic.light_storage` | `DataLayerStorageMap` (every use of its map), both `copy` methods, `SkyLightSectionStorage.onNodeAdded/onNodeRemoved` | map calls redirected | High | A mod that reads or writes `DataLayerStorageMap.map` directly: it stays empty |
| `logic.light_sources` | `ChunkSkyLightSources.findLowestSourceY` | body skipped | Low | A mixin on the same method |
| `culling.entities` | `LevelRenderer.extractVisibleEntities` (one call), `EntityRenderer` accessors, a field on `Entity` | result changed | Medium | An entity that draws more than about a block outside its culling box. Never hidden: players, named, glowing and leashed entities, text displays that show through blocks, sleeping and dying mobs, markers, phantoms, and renderers with their own `shouldRender` |
| `culling.block_entities` | `LevelRenderer.extractVisibleBlockEntities` (first loop), a field on `BlockEntity` | result changed | Medium | A block entity that draws more than 0.75 blocks outside its render box and its block |
| `culling.gui_batching` | `GuiRenderer.recordDraws/executeDraw/executeDrawRange` | calls wrapped | Low | A mod that binds GUI textures inside `executeDraw` |
| `culling.particle_batching` | `QuadParticleRenderState.prepare/renderRotatedQuad`, `BufferBuilder` accessors | body skipped for the vanilla format | Medium | Steps aside while a shader pack is on, and for any vertex format but the game's own |
| `culling.vertex_writing` | `BufferBuilder` (its memory writes and `beginVertex`), `ByteBufferBuilder` constructor, `resize`, `close`, `ModelPart.compile`, `ModelPart$Cube`, `SpriteCoordinateExpander` accessors | calls redirected | High | Another mod that redirects the same writes (Sodium-like): the start stops with an error. Whole boxes are written only for the game's own cubes, buffers and format and while no shader pack is on |
| `culling.terrain_blocks` | `RenderSectionRegion.getBlockState` | call wrapped | Low | A mod that changes blocks in the region while it is being built |
| `culling.terrain_light` | `BlockModelLighter$Cache` | body skipped | Medium | A mod that replaces the cache, or light that changes while one section is being built |
| `culling.visibility_graph` | `VisGraph.resolve` | body skipped | Low | A mod with its own cave culling |
| `culling.quad_sorting` | `VertexSorting.byDistance`, `MeshData$SortState.buildSortedIndexBuffer` | body replaced | Medium | A mod that writes its own index layout there |
| `culling.terrain_draws` | `UberGpuBuffer`, `CompiledSectionMesh`, `LevelRenderer.prepareChunkRenders` | table calls redirected, calls wrapped | Medium | Renderer mods that replace terrain drawing; another redirect of the same table calls |
| `culling.biome_colors` | `ClientLevel.calculateBlockTint` | call wrapped | Low | A mod that changes biomes on the client without the game's own reload of the chunk |
| `network.compression` | `CompressionEncoder.encode/allocateBuffer`, `CompressionDecoder.decode` | body skipped for normal packets | Medium | A mod that replaces the encoder; both cannot apply |
| `network.poi_saving` | `SectionStorage.writeChunk` | body skipped for `PoiManager` | Medium | A mod that stores extra data in the point of interest file from that method |
| `startup.model_dependencies` | `ModelManager.discoverModelDependencies` | repeated calls skipped | Low | A model that names other models each time it is asked |
| `startup.multipart_models` | `MultiPartModel$Unbaked`, `KeyValueCondition`, multipart `Selector`, `StateHolder` accessor | result replaced | Medium | A mod that tells the multipart models of two states apart by reference. Conditions of other types are asked as before |
| `startup.shape_cache` | `BlockStateBase.initCache`, `BlockBehaviour` accessor | result shared | Medium | A mod that writes into one state's shape cache would change it for states with the same shapes |
| `worldgen.noise` | `ImprovedNoise.noise/sampleAndLerp`, `PerlinNoise.getValue` | body replaced | Medium | Another noise mod (C2ME-like) |
| `worldgen.end_islands` | `EndIslandDensityFunction.getHeightValue`, `SimplexNoise` accessor | body replaced | Low | A mod that changes the shape of the End by a mixin on the same method |
| `worldgen.terrain_fill` | `NoiseChunk`, `NoiseChunk$NoiseInterpolator`, `DensityFunctions$Ap2` | body replaced | High | Another terrain filling mod. Density functions of other mods are asked as before |
| `worldgen.function_hashes` | the records in `DensityFunctions` | result kept | Low | A density function record that changes after it was made |
| `worldgen.surface_rules` | `SurfaceSystem.buildSurface`, `SurfaceRules$Context`, the vanilla rules and conditions, `BiomeManager` | body skipped | High | A mixin on one vanilla surface rule or condition. Rules and conditions of other mods are kept in the tree and asked as before |
| `worldgen.biome_search` | `Climate$RTree` nodes | body replaced | Medium | A mod that replaces the biome search (TerraBlender-like) |
| `worldgen.block_writes` | `ProtoChunk.setBlockState`, `FluidState.isEmpty` | height map part skipped, body replaced | Medium | A mixin on the end of `ProtoChunk.setBlockState`; a fluid whose emptiness changes |
| `worldgen.chunk_lookup` | `WorldGenRegion.getChunk` | early return | Low | A mixin on the start of `getChunk` that hands out other chunks |

The table names the classes of 26.1.2. What is different in newer versions:

| Switch | From | Classes hooked instead | What else could go wrong |
|---|---|---|---|
| `culling.entities`, `culling.block_entities` | 26.2 | `LevelExtractor.isEntityVisible`, `extractVisibleBlockEntities` | the same |
| `culling.gui_batching` | 26.2 | only the texture calls in `GuiRenderer.executeDraw` | the same |
| `culling.particle_batching` | 26.2 | `QuadParticleRenderState.buildLayer/renderRotatedQuad` | the same |
| `culling.vertex_writing` | 26.3 | also `BufferBuilder.setUv3`; no accessors on `SpriteCoordinateExpander` | the same |
| `culling.terrain_draws` | 26.3 | `LevelRenderer.extractSectionDrawGroups` | the same |
| `logic.hopper_sleep` | 26.3 | the same | A mod that changes what burns in a furnace without a reload |
| `worldgen.end_islands` | 26.3 | `EndIslandFunction.getHeightValue` | the same |
| `worldgen.surface_rules` | 26.3 | `MaterialSystem.buildSurface`; from 26.4 `ChunkTerrainBuilder` constructor and `MaterialSystem` | A mixin on one of the game's own material rules or conditions |
| `worldgen.noise`, `terrain_fill`, `function_hashes`, `chunk_lookup` | 26.3 | none, these switches are not there | |
| `culling.quad_hashes` | 26.4 | `BakedQuad.hashCode`, a field on `BakedQuad`; not there before 26.4 | A mod that changes the corners of a finished `BakedQuad` in place. A mod's own renderer that never asks for the hash is not touched |

## By kind of mod

- **Recipe viewers (BEI, JEI, EMI, REI):** draw through the normal GUI. Only `culling.gui_batching` is on their path; it changes how buffers are filled, not what or in which order. `memory.quads` shares item model quads they only read.
- **Pipe and storage mods:** a hopper next to a container from another mod never sleeps. Pipes that insert into or extract from vanilla containers go through `setItem`, `removeItem` or an item handler, which report the change and wake the hopper.
- **Entity mods:** entities that override `canBeCollidedWith` or `canCollideWith` are found by class and keep vanilla behavior, multipart entities included. Large models should report their size in `getBoundingBoxForCulling`, as vanilla already asks.
- **Shader mods:** while a shader pack is on, the `culling.*` switches step aside (`Shaders`): a mob behind a wall can still throw a shadow, and a pack can add data to each vertex. With the pack off they work as usual.
  Opal Shaders 1.1.0 is tested with a small pack of our own (`bench/shaderpack`), not with the well-known packs. Iris and its ports are asked through Iris's public API and OptiFine through `net.optifine.Config.isShaders`; neither has been run, and the OptiFine name is not confirmed.
  If a class is there but does not answer, a pack counts as on. A shader mod that is none of these is not noticed: turn off `culling.entities` and `culling.block_entities` for it.
- **World generation mods:** data packs and new biomes, surface rules and density functions work; what Anvil does not know is asked the game's way. The terrain of all 38 ItMeCasey mods together is the same with Anvil off and on.
- **Renderer mods that replace terrain drawing:** not tested. They do the work of the `culling.vertex_writing`, `terrain_*`, `biome_colors`, `visibility_graph`, `quad_sorting` and `quad_hashes` switches themselves; turn those off.
- **FerriteCore, ModernFix, Lithium ports:** overlap with `memory.*` and `logic.*`. Run one, or turn off the overlapping switches.
