package com.itmecasey.anvil.forge.dev;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraftforge.event.server.ServerStartedEvent;

/**
 * ANVIL_BENCH=gen times new chunks from a fixed seed in every dimension, gensteps the heavy steps alone on one thread. ANVIL_BENCH=gencheck prints a hash of every chunk instead, to compare Anvil off and on:
 * first up to the caves, then finished ones. The game places trees and ores in whatever order neighbors finish, so here they get theirs one at a time.
 */
public final class GenRun {
    private static final int SIZE = Integer.parseInt(System.getenv().getOrDefault("ANVIL_GEN_SIZE", "16"));
    private static final List<ResourceKey<Level>> LEVELS = List.of(Level.OVERWORLD, Level.NETHER, Level.END);
    /** Corners in chunks, far apart so they meet different biomes; the End's outer islands start at 64. */
    private static final int[][] PLACES = {{-60, -60}, {300, 40}, {-500, 700}, {1200, -900}};

    private GenRun() {
    }

    public static void install() {
        ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> {
            MinecraftServer server = event.getServer();
            if ("gensteps".equals(System.getenv("ANVIL_BENCH"))) {
                LEVELS.forEach(key -> steps(server.getLevel(key)));
            } else if ("gen".equals(System.getenv("ANVIL_BENCH"))) {
                LEVELS.forEach(key -> make(server.getLevel(key), 200, 200, 8, ChunkStatus.FULL));
                LEVELS.forEach(key -> time(server.getLevel(key)));
            } else {
                LEVELS.forEach(key -> check(server.getLevel(key)));
            }
            System.out.println("BENCH DONE");
            server.halt(false);
        });
    }

    /** The generator's own steps, which this version runs as one job per chunk. Making the noise chunk also works out the terrain's shape. */
    private static final class Steps {
        final ServerLevel level;
        final NoiseBasedChunkGenerator generator;
        final RandomState random;
        final NoiseSettings shape;
        final Method volume = method("chunkVolume");
        final Method fields = method("chunkSamplerFields");
        final Method create = method("createNoiseChunk");
        final Method carve = method("generateCarvingMask");

        Steps(ServerLevel level) {
            this.level = level;
            this.generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
            this.random = level.getChunkSource().randomState();
            this.shape = this.generator.generatorSettings().value().noiseSettings().clampToHeightAccessor(level);
        }

        private static Method method(String name) {
            Method found = Arrays.stream(NoiseBasedChunkGenerator.class.getDeclaredMethods()).filter(method -> method.getName().equals(name)).findFirst().orElseThrow();
            found.setAccessible(true);
            return found;
        }

        NoiseChunk create(ChunkAccess chunk) throws ReflectiveOperationException {
            Object volume = this.volume.invoke(null, chunk, this.shape);
            Object fields = this.fields.invoke(null, chunk, Blender.empty(), this.level.structureManager(), volume);
            return (NoiseChunk) this.create.invoke(this.generator, this.random, volume, fields);
        }

        CarvingMask carve(NoiseChunk noise, ChunkAccess chunk) throws ReflectiveOperationException {
            var biomes = this.generator.getBiomeSource().createResolver(this.generator.generatorSettings().value().noiseRouter().createClimateSampler(noise.cachingSamplers()));
            return (CarvingMask) this.carve.invoke(this.generator, chunk, Blender.empty(), this.random, null, biomes, chunk.getHeightAccessorForGeneration(), this.random.verticalAnchors());
        }

        void surface(NoiseChunk noise, ChunkAccess chunk, MaterialRule rules, CarvingMask caves) {
            new ChunkTerrainBuilder(this.random, noise.cachingSamplers(), noise.volumeWithBlocks(), rules, chunk, possible(chunk)).fillChunk(chunk, noise, caves);
        }

        MaterialRule rules() {
            return this.generator.generatorSettings().value().materialRule().value();
        }
    }

    /** The heavy steps on one thread, by its processor time: the terrain's shape, its caves, and filling the chunk with its surface. */
    private static void steps(ServerLevel level) {
        try {
            var threads = ManagementFactory.getThreadMXBean();
            Steps steps = new Steps(level);
            List<ChunkAccess> chunks = new ArrayList<>();
            for (int[] place : PLACES) {
                chunks.addAll(make(level, place[0] + 30, place[1] + 30, 3, ChunkStatus.BIOMES));
            }
            // The first rounds warm up; the rest are added up, because this clock moves in steps of 16 ms on Windows.
            long[] times = new long[3];
            for (int round = 0; round < 26; round++) {
                if (round == 6) {
                    times = new long[3];
                }
                for (ChunkAccess chunk : chunks) {
                    LevelChunkSection[] sections = chunk.getSections();
                    LevelChunkSection[] bare = Arrays.stream(sections).map(LevelChunkSection::copy).toArray(LevelChunkSection[]::new);
                    long start = threads.getCurrentThreadCpuTime();
                    try (NoiseChunk noise = steps.create(chunk)) {
                        long shaped = threads.getCurrentThreadCpuTime();
                        CarvingMask caves = steps.carve(noise, chunk);
                        long carved = threads.getCurrentThreadCpuTime();
                        steps.surface(noise, chunk, steps.rules(), caves);
                        long done = threads.getCurrentThreadCpuTime();
                        times[0] += shaped - start;
                        times[1] += carved - shaped;
                        times[2] += done - carved;
                    }
                    System.arraycopy(bare, 0, sections, 0, bare.length);
                }
            }
            double count = chunks.size() * 20 * 1e6;
            System.out.printf("BENCH steps %s shape_ms=%.3f carve_ms=%.3f surface_ms=%.3f%n", level.dimension().identifier().getPath(), times[0] / count, times[1] / count, times[2] / count);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<ChunkAccess> make(ServerLevel level, int minX, int minZ, int size, ChunkStatus status) {
        List<CompletableFuture<ChunkAccess>> waiting = new ArrayList<>();
        for (int i = 0; i < size * size; i++) {
            waiting.add(level.getChunkSource().getChunkFuture(minX + i % size, minZ + i / size, status, true).thenApply(result -> result.orElse(null)));
        }
        level.getServer().managedBlock(CompletableFuture.allOf(waiting.toArray(new CompletableFuture<?>[0]))::isDone);
        return waiting.stream().map(CompletableFuture::join).toList();
    }

    private static void time(ServerLevel level) {
        var system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long cpu = system.getProcessCpuTime();
        long start = System.nanoTime();
        make(level, 80, 80, SIZE, ChunkStatus.FULL);
        double count = SIZE * SIZE * 1e6;
        System.out.printf("BENCH gen %s ms_per_chunk=%.2f cpu_ms_per_chunk=%.2f%n", level.dimension().identifier().getPath(), (System.nanoTime() - start) / count,
                (system.getProcessCpuTime() - cpu) / count);
    }

    private static void check(ServerLevel level) {
        for (int[] place : PLACES) {
            make(level, place[0], place[1], 8, ChunkStatus.TERRAIN).forEach(chunk -> print(level, "terrain", chunk));
        }
        surfaces(level);
        // Asked for one by one up to this step, no two chunks place features at the same time.
        List<ChunkAccess> finished = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            finished.addAll(make(level, PLACES[1][0] + i % 8, PLACES[1][1] + i / 8, 1, ChunkStatus.FEATURES));
        }
        finished.forEach(chunk -> print(level, "finished", chunk));
    }

    /** The surface of the same bare chunks from the known rules, from foreign ones, and from a mix. */
    private static void surfaces(ServerLevel level) {
        Steps steps = new Steps(level);
        MaterialRule rules = steps.rules();
        int wrong = 0;
        int changed = 0;
        for (ChunkAccess chunk : make(level, PLACES[2][0] + 40, PLACES[2][1] + 40, 6, ChunkStatus.BIOMES)) {
            LevelChunkSection[] sections = chunk.getSections();
            List<Long> results = new ArrayList<>();
            try (NoiseChunk noise = steps.create(chunk)) {
                long unbuilt = blocks(chunk);
                LevelChunkSection[] bare = Arrays.stream(sections).map(LevelChunkSection::copy).toArray(LevelChunkSection[]::new);
                for (var source : List.of(rules, ForeignRules.wrap(rules), MaterialRules.sequence(ForeignRules.never(), rules))) {
                    for (int i = 0; i < sections.length; i++) {
                        sections[i] = bare[i].copy();
                    }
                    steps.surface(noise, chunk, source, null);
                    results.add(blocks(chunk));
                }
                changed += results.getFirst() == unbuilt ? 0 : 1;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            wrong += results.stream().distinct().count() == 1 ? 0 : 1;
        }
        System.out.printf("GEN %s foreign surface rules, %d chunks differ, %d have a surface%n", level.dimension().identifier().getPath(), wrong, changed);
    }

    private static Set<Holder<Biome>> possible(ChunkAccess chunk) {
        Set<Holder<Biome>> biomes = new HashSet<>();
        chunk.collectBiomesInPalette(biomes);
        return biomes;
    }

    private static long blocks(ChunkAccess chunk) {
        long blocks = 0;
        for (LevelChunkSection section : chunk.getSections()) {
            for (int at = 0; at < 4096; at++) {
                blocks = blocks * 31 + Block.getId(section.getBlockState(at & 15, at >> 8, at >> 4 & 15));
            }
        }
        return blocks;
    }

    private static void print(ServerLevel level, String stage, ChunkAccess chunk) {
        long biomes = 0;
        long heights = 0;
        for (LevelChunkSection section : chunk.getSections()) {
            for (int at = 0; at < 4096; at++) {
                biomes = biomes * 31 + section.getBiome(at & 15, at >> 8, at >> 4 & 15).unwrapKey().orElseThrow().identifier().hashCode();
            }
        }
        for (Heightmap.Types type : Heightmap.Types.values()) {
            for (int at = 0; chunk.hasPrimedHeightmap(type) && at < 256; at++) {
                heights = heights * 31 + chunk.getHeight(type, at & 15, at >> 4);
            }
        }
        System.out.printf("GEN %s %s %s blocks=%x biomes=%x heights=%x%n", level.dimension().identifier().getPath(), stage, chunk.getPos(), blocks(chunk), biomes, heights);
    }
}
