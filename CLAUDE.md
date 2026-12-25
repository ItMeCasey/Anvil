# Anvil

Performance mod for Forge 26.x: 26.1.2, 26.2, 26.3, 26.4 and 26.4.1, one folder each. Mixins only, no Barely Core, no other dependencies.

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): modules, mixin packages, switches, version boundary
- [docs/CONFLICTS.md](docs/CONFLICTS.md): every vanilla class touched, the risk, and which mods may clash
- [docs/BENCHMARKS.md](docs/BENCHMARKS.md): how to measure, and the results
- [PROJECT_STATUS.md](PROJECT_STATUS.md): what is done

Rules for a change here:

- One switch per optimization. The mixin's package is its switch: `mixin.logic.hopper_sleep.*` belongs to `logic.hopper_sleep`.
- Same behavior as vanilla, proven: a check in `SelfTest` against the unchanged class, and `bench/world.sh` must print PASS twice.
- Every optimization has an off and on number in `docs/BENCHMARKS.md`, also when it gains nothing.
- Code that needs no Minecraft class goes in `common/`.
- Never commit Minecraft source. Tests load the original class from the game jar (`Unmixed`).

Commands, from `forge-<version>/`, through the Gradle slot wrapper; the scripts in `bench/` take the version from `ANVIL_MC` (26.1.2 when not set):

- Build and unit tests: `./gradlew build`
- Self test: `MOD_SELFTEST=1 ./gradlew runServer -PdevTools`; with other mods in `run/mods` use `ANVIL_SELFTEST=1`
- World comparison: `bash bench/world.sh`; speed: `python bench/server.py`, `python bench/client.py`; world generation: `bash bench/gen.sh`
