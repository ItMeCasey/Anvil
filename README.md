![Anvil](branding/banners/banner.png)

# Anvil

Performance optimizations for Forge: less memory, faster loading, faster world generation, faster server ticks, faster frames. The game behaves as before.

- [Wiki](https://itmecasey.com/wiki/anvil/)
- 52 optimizations, each with its own switch in `config/anvil-common.toml` and on a config screen ([list](docs/ARCHITECTURE.md#optimizations)); 48 on Minecraft 26.3 and 49 from 26.4 on, where the game does four of them itself
- [What it changes in the game, and which mods may clash](docs/CONFLICTS.md)
- [Measurements](docs/BENCHMARKS.md), including the ones that gained nothing

Mod id `anvil`, standalone, MIT license.
