# Anvil

Performance optimizations for Forge.

- Mod id: `anvil`
- First target: Forge 26.1.2, standalone (no Barely Core; Casey's exception).
- License: MIT

## What it does
Performance optimizations for Forge 26.x: memory, tick logic, and client frame times, chosen from measurements.

## Content
No items, blocks or recipes. Config-gated mixin modules.

## How it plays
Invisible to the player; gameplay stays vanilla. Every module can be switched off.

## First iteration
Benchmark harness and server and client baselines on Forge 26.1.2 with all of the studio's Forge mods, then a hot spot report and hook list. No mixins until the hook list is approved.

## Later
Approved optimization modules; ports to 26.2 and 26.3; a renderer is decided after the baseline.

## Dependencies
Forge and Mixin only. No Barely Core.

## Look
No in-game UI in the first iteration.

## Questions asked
- Q: What hurts most today? A: RAM and load time, server TPS, client FPS
- Q: Public or private repository? A: Public
- Q: Which exception to the usual setup? A: No Barely Core, Forge first
- Q: How should we start? A: Measure first
- Q: Which Forge version first? A: 26.1.2
- Q: What should the baseline run against? A: All my Forge mods
- Q: What should it be called? A: Anvil, if nothing on CurseForge has that name

## Compatibility (required for the first release)

- [x] BEI, JEI, REI, EMI, or "adds no items, blocks, fluids or recipes"
- [x] SMWTI or Jade, or "adds no blocks or entities"
- [x] ModJS global, then the KubeJS bridge and datapack JSON: not needed (Casey, 2026-12-25). Anvil adds no content for scripts to change; its switches are in a config file
