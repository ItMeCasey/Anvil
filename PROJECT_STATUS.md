# Project Status
<!-- status-format: 1 -->
Updated: 2026-12-24
Summary: Performance optimizations for Forge, first for Minecraft 26.1.2; all planned optimizations are written, tested and measured.
Spend: none

## Foundation
- [x] Repository, pinned scaffold and Command Center entry (w:1)
- [x] One switch per optimization, mixin files split into one file per module (w:2)
- [x] Architecture, conflict matrix and lean CLAUDE.md (w:1)

## Optimizations, Forge 26.1.2
- [x] Memory: state tables, face arrays, quads, identifiers, unbaked models (w:4)
- [x] Logic: entity and block collision, points of interest, hoppers, scheduled ticks, random ticks, fluids (w:5)
- [x] Mobs and explosions: path types, brains, line of sight, nearest target, explosions (w:4)
- [x] Lighting: spreading, storage, sky sources (w:4)
- [x] World generation: noise, terrain filling, surface rules, biome search (w:4)
- [x] Culling and drawing: entities, block entities, GUI, particles (w:4)
- [x] Movement: full block shapes, block effects, heads in blocks (w:3)
- [x] Drawing: vertex writing, terrain meshes, sorting (w:4)
- [x] Shader mods: culling and batching step aside while a pack is on, tested with Opal (w:2)
- [ ] Tested with OptiFine, and Opal with a well-known pack (w:2)
- [x] Network: packet compression, saving points of interest (w:2)
- [x] Gaps found by profiling: mob tracking, redstone wires, resting items and orbs, terrain draw list, biome colors, chunk lookups (w:4)
- [x] Startup: model dependencies, multipart models, shape caches (w:4)

## Proof
- [x] Self test against the unchanged game classes (w:3)
- [x] Seeded machine world ends the same with Anvil off and on (w:3)
- [x] Server measurements, vanilla and all mods (w:2)
- [x] Reviewed by a second reader, and the findings fixed (w:2)
- [x] Client measurements and picture comparison, vanilla and all mods (w:3)
- [x] Server tick with all mods measured again on a quiet PC (w:1)
- [x] Scenes with players, redstone, drops, recipes and flying, measured on the build PC (w:2)
- [x] Casey has played it and approved it (w:1)

## Other versions
- [ ] Forge 26.2 (w:3)
- [ ] Forge 26.3 (w:3)

## Branding and listing
- [x] Icon picked and in the mod (w:1)
- [x] Banners, description and listing (w:2)
- [ ] CurseForge project created and id recorded (w:1)
- [ ] Wiki built (w:2)
- [ ] Wiki live (w:1)

## Testing and release
- [ ] Shared CI installed and green (w:1)
- [ ] First release on CurseForge (w:1)
