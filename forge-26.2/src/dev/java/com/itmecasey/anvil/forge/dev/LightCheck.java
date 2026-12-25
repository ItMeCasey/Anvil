package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.logic.LightParts;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.BlockLightSectionStorage;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.LightEventListener;
import net.minecraft.world.level.lighting.SkyLightEngine;
import net.minecraft.world.level.lighting.SkyLightSectionStorage;
import org.jspecify.annotations.Nullable;

/** The game's own light engine and the live one get the same chunks and changes; every light value must be the same. */
final class LightCheck {
    private static @Nullable Class<?> vanillaType;

    private LightCheck() {
    }

    /** One light engine over some chunks. The changed sections it reports are kept, because players are sent those. */
    private static final class Lights implements LightChunkGetter {
        final Chunks chunks;
        final LightEventListener engine;
        final Method layer;
        final LongOpenHashSet reported = new LongOpenHashSet();

        Lights(Chunks chunks, boolean vanilla) throws ReflectiveOperationException {
            this.chunks = chunks;
            if (vanillaType == null) {
                vanillaType = Unmixed.load(LevelLightEngine.class, LightEngine.class, BlockLightEngine.class, SkyLightEngine.class, LayerLightSectionStorage.class,
                        BlockLightSectionStorage.class, SkyLightSectionStorage.class, DataLayerStorageMap.class);
            }
            Class<?> type = vanilla ? vanillaType : LevelLightEngine.class;
            this.engine = (LightEventListener) type.getConstructor(LightChunkGetter.class, boolean.class, boolean.class).newInstance(this, true, true);
            this.layer = type.getMethod("getLayerListener", LightLayer.class);
        }

        @Override
        public @Nullable LightChunk getChunkForLighting(int x, int z) {
            return chunks.get(x, z);
        }

        @Override
        public void onLightUpdate(LightLayer layer, SectionPos pos) {
            reported.add(pos.asLong() * 2 + layer.ordinal());
        }

        @Override
        public BlockGetter getLevel() {
            return chunks.level;
        }

        LayerLightEventListener layer(LightLayer which) throws ReflectiveOperationException {
            return (LayerLightEventListener) layer.invoke(engine, which);
        }

        void sections(ChunkAccess chunk) {
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                if (!chunk.getSections()[i].hasOnlyAir()) {
                    engine.updateSectionStatus(SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)), false);
                }
            }
        }

        /** As the server does it: first the chunk's sections, then its light once the neighbors have theirs. */
        void lightAll() {
            for (ChunkAccess chunk : chunks.all) {
                sections(chunk);
            }
            engine.runLightUpdates();
            for (ChunkAccess chunk : chunks.all) {
                engine.propagateLightSources(chunk.getPos());
                engine.runLightUpdates();
            }
        }
    }

    private static final class Chunks {
        final ServerLevel level;
        final int size;
        final int min;
        final ChunkAccess[] all;

        Chunks(ServerLevel level, int size) {
            this.level = level;
            this.size = size;
            this.min = 0;
            this.all = new ChunkAccess[size * size];
            for (int i = 0; i < all.length; i++) {
                all[i] = new ProtoChunk(new ChunkPos(i % size, i / size), UpgradeData.EMPTY, level, level.palettedContainerFactory(), null);
            }
        }

        /** The level's own loaded chunks, half of them in the wrapper that the server's light gets. */
        Chunks(ServerLevel level, int min, int size) {
            this.level = level;
            this.size = size;
            this.min = min;
            this.all = new ChunkAccess[size * size];
            for (int i = 0; i < all.length; i++) {
                LevelChunk chunk = level.getChunk(min + i % size, min + i / size);
                all[i] = i % 2 == 0 ? chunk : new ImposterProtoChunk(chunk, false);
            }
        }

        @Nullable ChunkAccess get(int chunkX, int chunkZ) {
            int x = chunkX - min;
            int z = chunkZ - min;
            return x < 0 || z < 0 || x >= size || z >= size ? null : all[z * size + x];
        }

        void sources() {
            for (ChunkAccess chunk : all) {
                chunk.initializeLightSources();
            }
        }

        BlockState set(BlockPos pos, BlockState state, List<Lights> engines) {
            ChunkAccess chunk = get(pos.getX() >> 4, pos.getZ() >> 4);
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(pos.getY()));
            boolean empty = section.hasOnlyAir();
            BlockState old = section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state, false);
            if (section.hasOnlyAir() != empty) {
                engines.forEach(lights -> lights.engine.updateSectionStatus(SectionPos.of(pos), !empty));
            }
            if (LightEngine.hasDifferentLightProperties(old, state)) {
                chunk.getSkyLightSources().update(chunk, pos.getX() & 15, pos.getY(), pos.getZ() & 15);
                engines.forEach(lights -> lights.engine.checkBlock(pos));
            }
            return old;
        }
    }

    private static BlockState[] mixed() {
        return new BlockState[] {
                Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.TORCH.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.OAK_LEAVES.defaultBlockState(), Blocks.WATER.defaultBlockState(), Blocks.LAVA.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState(),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), Blocks.STONE_SLAB.defaultBlockState(),
                Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP),
                Blocks.GLOWSTONE.defaultBlockState(), Blocks.REDSTONE_LAMP.defaultBlockState(), Blocks.TINTED_GLASS.defaultBlockState(), Blocks.SNOW.defaultBlockState(),
                Blocks.LIGHT.defaultBlockState(), Blocks.FARMLAND.defaultBlockState(), Blocks.PISTON.defaultBlockState(), Blocks.ICE.defaultBlockState()};
    }

    /** Hills, caves, water, trees, lava and torches, about as much of each as in a normal world. */
    private static Chunks hills(ServerLevel level, int size, long seed) {
        Chunks chunks = new Chunks(level, size);
        BlockState[] mixed = mixed();
        Random random = new Random(seed);
        for (ChunkAccess chunk : chunks.all) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int wx = chunk.getPos().getBlockX(x);
                    int wz = chunk.getPos().getBlockZ(z);
                    int top = (int) (70 + 14 * Math.sin(wx / 17.0) * Math.cos(wz / 23.0) + 5 * Math.sin((wx + wz) / 7.0));
                    boolean tree = random.nextInt(40) == 0;
                    for (int y = -64; y <= Math.max(top + 6, 66); y++) {
                        BlockState state = Blocks.AIR.defaultBlockState();
                        double cave = Math.sin(wx / 9.0 + y / 11.0) + Math.sin(y / 7.0) + Math.cos(wz / 8.0 - y / 13.0);
                        if (y <= top) {
                            state = cave > 1.7 ? random.nextInt(500) == 0 ? mixed[random.nextInt(mixed.length)] : Blocks.AIR.defaultBlockState()
                                    : cave > 1.5 && random.nextInt(60) == 0 ? Blocks.LAVA.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        } else if (y <= 64) {
                            state = Blocks.WATER.defaultBlockState();
                        } else if (tree && y > top + 2) {
                            state = Blocks.OAK_LEAVES.defaultBlockState();
                        }
                        if (!state.isAir()) {
                            chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
                        }
                    }
                }
            }
        }
        return chunks;
    }

    private static Chunks flat(ServerLevel level, int size) {
        Chunks chunks = new Chunks(level, size);
        for (ChunkAccess chunk : chunks.all) {
            for (int at = 0; at < 4096; at++) {
                chunk.getSection(0).setBlockState(at & 15, at >> 8, at >> 4 & 15, Blocks.STONE.defaultBlockState(), false);
            }
            for (int i = 1; i < 10; i++) { // As many sections with light data as in a normal world.
                chunk.getSection(i).setBlockState(0, 0, 0, Blocks.GLASS.defaultBlockState(), false);
            }
        }
        chunks.sources();
        return chunks;
    }

    /** Every light value of both kinds, which sections have data, which were reported as changed, and what is read outside of them. */
    private static long compare(Chunks chunks, Lights expected, Lights actual, long[] wrong) throws ReflectiveOperationException {
        long values = 0;
        for (LightLayer which : LightLayer.values()) {
            LayerLightEventListener a = expected.layer(which);
            LayerLightEventListener b = actual.layer(which);
            for (int x = chunks.min - 1; x <= chunks.min + chunks.size; x++) {
                for (int z = chunks.min - 1; z <= chunks.min + chunks.size; z++) {
                    for (int y = chunks.level.getMinSectionY() - 1; y <= chunks.level.getMaxSectionY() + 1; y++) {
                        SectionPos pos = SectionPos.of(x, y, z);
                        DataLayer one = a.getDataLayerData(pos);
                        DataLayer two = b.getDataLayerData(pos);
                        BlockPos inside = pos.origin().offset(3, 7, 12);
                        if ((one == null) != (two == null) || one != null && !Arrays.equals(one.copy().getData(), two.copy().getData()) || a.getLightValue(inside) != b.getLightValue(inside)) {
                            wrong[0]++;
                        }
                        values += one == null ? 0 : 4096;
                    }
                }
            }
        }
        if (!expected.reported.equals(actual.reported)) {
            wrong[1]++;
        }
        return values;
    }

    static void run(ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        sources(level, check);
        parts(check);
        long values = 0;
        long steps = 0;
        long[] wrong = new long[3];
        int rounds = 0;
        Random random = new Random(21);
        BlockState[] mixed = mixed();
        for (int world = 0; world < 3; world++) {
            Chunks chunks = hills(level, 4, 100 + world);
            chunks.sources();
            Lights vanilla = new Lights(chunks, true);
            Lights live = new Lights(chunks, false);
            List<Lights> both = List.of(vanilla, live);
            both.forEach(Lights::lightAll);
            values += compare(chunks, vanilla, live, wrong);
            for (int round = 0; round < 120; round++, rounds++) {
                BlockPos center = new BlockPos(random.nextInt(64), random.nextInt(180) - 62, random.nextInt(64));
                int kind = random.nextInt(10);
                if (kind == 0) { // A chunk goes and comes back, its light kept or not.
                    ChunkAccess chunk = chunks.all[random.nextInt(16)];
                    boolean keep = random.nextBoolean();
                    for (Lights lights : both) {
                        lights.engine.setLightEnabled(chunk.getPos(), false);
                        lights.engine.getClass().getMethod("retainData", ChunkPos.class, boolean.class).invoke(lights.engine, chunk.getPos(), keep);
                        for (int i = 0; i < chunk.getSectionsCount(); i++) {
                            lights.engine.updateSectionStatus(SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)), true);
                        }
                        lights.engine.runLightUpdates();
                    }
                    values += compare(chunks, vanilla, live, wrong);
                    for (Lights lights : both) {
                        lights.sections(chunk);
                        lights.engine.propagateLightSources(chunk.getPos());
                    }
                } else if (kind == 1) { // Light from the server, as a client gets it.
                    byte[] data = new byte[2048];
                    random.nextBytes(data);
                    LightLayer which = LightLayer.values()[random.nextInt(2)];
                    for (Lights lights : both) {
                        lights.engine.getClass().getMethod("queueSectionData", LightLayer.class, SectionPos.class, DataLayer.class)
                                .invoke(lights.engine, which, SectionPos.of(center), new DataLayer(data.clone()));
                    }
                } else {
                    int count = kind < 5 ? 1 : 1 + random.nextInt(400);
                    int spread = 1 + random.nextInt(30);
                    boolean clear = random.nextInt(3) == 0;
                    for (int i = 0; i < count; i++) {
                        BlockPos pos = new BlockPos(center.getX() + random.nextInt(spread) & 63, center.getY() + random.nextInt(spread), center.getZ() + random.nextInt(spread) & 63);
                        chunks.set(pos, clear ? Blocks.AIR.defaultBlockState() : mixed[random.nextInt(mixed.length)], both);
                    }
                }
                int expected = vanilla.engine.runLightUpdates();
                steps += expected;
                if (expected != live.engine.runLightUpdates()) {
                    wrong[2]++;
                }
                values += compare(chunks, vanilla, live, wrong);
            }
        }
        Chunks loaded = new Chunks(level, -4, 12);
        Lights vanilla = new Lights(loaded, true);
        Lights live = new Lights(loaded, false);
        vanilla.lightAll();
        live.lightAll();
        values += compare(loaded, vanilla, live, wrong);
        check.accept("light (" + rounds + " rounds of changes, " + steps + " steps, " + values + " values; wrong: " + wrong[0] + " sections, " + wrong[1] + " reports, " + wrong[2] + " step counts)",
                steps > 1_000_000 && wrong[0] + wrong[1] + wrong[2] == 0);
    }

    /** Where the sky ends in each column, against the unchanged class. */
    private static void sources(ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        Class<?> type = Unmixed.load(ChunkSkyLightSources.class);
        Method fill = type.getMethod("fillFrom", ChunkAccess.class);
        Method lowest = type.getMethod("getLowestSourceY", int.class, int.class);
        int columns = 0;
        int wrong = 0;
        BlockState[] mixed = mixed();
        Random random = new Random(4);
        for (int world = 0; world < 2; world++) {
            for (ChunkAccess chunk : hills(level, 5, 40 + world).all) {
                for (int i = 0; i < 600; i++) { // Shapes above each other, up in the air.
                    chunk.getSection(9).setBlockState(random.nextInt(16), random.nextInt(16), random.nextInt(16), mixed[random.nextInt(mixed.length)], false);
                }
                Object expected = type.getConstructor(net.minecraft.world.level.LevelHeightAccessor.class).newInstance(level);
                fill.invoke(expected, chunk);
                chunk.initializeLightSources();
                for (int at = 0; at < 256; at++, columns++) {
                    if (!lowest.invoke(expected, at & 15, at >> 4).equals(chunk.getSkyLightSources().getLowestSourceY(at & 15, at >> 4))) {
                        wrong++;
                    }
                }
            }
        }
        check.accept("where the sky ends (" + columns + " columns, " + wrong + " wrong)", columns > 0 && wrong == 0);
    }

    /** The shared columns against plain maps; an earlier copy must never change. */
    private static void parts(BiConsumer<String, Boolean> check) {
        Random random = new Random(8);
        LightParts parts = new LightParts();
        Map<Long, DataLayer> plain = new HashMap<>();
        List<LightParts> copies = new ArrayList<>();
        List<Map<Long, DataLayer>> plainCopies = new ArrayList<>();
        long[] keys = new long[6000];
        Arrays.setAll(keys, i -> SectionPos.asLong(random.nextInt(60) - 30, random.nextInt(26) - 5, random.nextInt(60) - 30));
        int wrong = 0;
        for (int i = 0; i < 60000; i++) {
            long key = keys[random.nextInt(Math.min(keys.length, 10 + i / 5))];
            if (random.nextInt(i / 10000 % 2 == 0 ? 4 : 2) == 0) {
                wrong += parts.remove(key) == plain.remove(key) ? 0 : 1;
            } else {
                DataLayer layer = new DataLayer(i & 15);
                wrong += parts.put(key, layer) == plain.put(key, layer) ? 0 : 1;
            }
            if (i % 1500 == 0) {
                copies.add(parts.copy());
                plainCopies.add(new HashMap<>(plain));
            }
        }
        copies.add(parts);
        plainCopies.add(plain);
        for (int i = 0; i < copies.size(); i++) {
            for (long key : keys) {
                wrong += copies.get(i).get(key) == plainCopies.get(i).get(key) ? 0 : 1;
            }
        }
        check.accept("light data (60000 changes, " + copies.size() + " copies, " + wrong + " wrong)", wrong == 0);
    }

    /** ANVIL_QUICK=light_pairs: the small operations, old and new in turn. */
    static void pairs(ServerLevel level) throws ReflectiveOperationException {
        Chunks hills = hills(level, 7, 5);
        Class<?> type = Unmixed.load(ChunkSkyLightSources.class);
        Method fill = type.getMethod("fillFrom", ChunkAccess.class);
        Object old = type.getConstructor(net.minecraft.world.level.LevelHeightAccessor.class).newInstance(level);
        Chunks wide = flat(level, 41);
        Lights[] engines = {new Lights(wide, true), new Lights(wide, false)};
        BlockPos[] places = new BlockPos[4096];
        Random random = new Random(9);
        Arrays.setAll(places, i -> new BlockPos(random.nextInt(656), random.nextInt(60) - 70, random.nextInt(656)));
        for (Lights lights : engines) {
            lights.lightAll();
        }
        for (int round = 0; round < 5; round++) {
            time("light.sky_sources.chunk vanilla", 49, () -> {
                try {
                    for (ChunkAccess chunk : hills.all) {
                        fill.invoke(old, chunk);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            time("light.sky_sources.chunk live", 49, hills::sources);
            for (Lights lights : engines) {
                var sky = lights.layer(LightLayer.SKY);
                var block = lights.layer(LightLayer.BLOCK);
                time("light.read " + (lights == engines[0] ? "vanilla" : "live"), 8192, () -> {
                    int sum = 0;
                    for (BlockPos pos : places) {
                        sum += sky.getLightValue(pos) + block.getLightValue(pos);
                    }
                    Micro.keep(sum);
                });
            }
        }
    }

    static void bench(ServerLevel level) {
        if ("light_pairs".equals(System.getenv("ANVIL_QUICK"))) {
            try {
                pairs(level);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return;
        }
        try {
            Chunks hills = hills(level, 7, 5);
            time("light.sky_sources.chunk", 49, hills::sources);
            Chunks wide = flat(level, 41);
            BlockState stone = Blocks.STONE.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int round = 0; round < 2; round++) {
                for (boolean vanilla : new boolean[] {true, false}) {
                    String who = vanilla ? " vanilla" : " live";
                    time("light.new_chunk" + who, 49, () -> {
                        try {
                            new Lights(hills, vanilla).lightAll();
                        } catch (ReflectiveOperationException e) {
                            throw new IllegalStateException(e);
                        }
                    });
                    Lights near = new Lights(hills, vanilla);
                    near.lightAll();
                    changes(who, "small_world", hills, near, 56, 90);
                    Lights far = new Lights(wide, vanilla);
                    far.lightAll();
                    changes(who, "wide_world", wide, far, 328, -47);
                    var sky = far.layer(LightLayer.SKY);
                    var block = far.layer(LightLayer.BLOCK);
                    BlockPos[] places = new BlockPos[4096];
                    Random random = new Random(9);
                    Arrays.setAll(places, i -> new BlockPos(random.nextInt(656), random.nextInt(60) - 70, random.nextInt(656)));
                    time("light.read" + who, 8192, () -> {
                        int sum = 0;
                        for (BlockPos pos : places) {
                            sum += sky.getLightValue(pos) + block.getLightValue(pos);
                        }
                        Micro.keep(sum);
                    });
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void changes(String who, String where, Chunks chunks, Lights lights, int xz, int y) {
        List<Lights> one = List.of(lights);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos pos = new BlockPos(xz, y, xz);
        time("light.torch." + where + who, 2, () -> {
            for (BlockState state : new BlockState[] {Blocks.GLOWSTONE.defaultBlockState(), air}) {
                chunks.set(pos, state, one);
                lights.engine.runLightUpdates();
            }
        });
        time("light.dirt." + where + who, 2, () -> { // A block that hardly changes any light.
            for (BlockState state : new BlockState[] {Blocks.STONE.defaultBlockState(), air}) {
                chunks.set(pos, state, one);
                lights.engine.runLightUpdates();
            }
        });
        time("light.roof." + where + who, 2, () -> {
            for (BlockState state : new BlockState[] {Blocks.STONE_SLAB.defaultBlockState(), air}) {
                for (int i = 0; i < 1024; i++) {
                    chunks.set(pos.offset((i & 31) - 16, 8, (i >> 5) - 16), state, one);
                }
                lights.engine.runLightUpdates();
            }
        });
    }

    private static void time(String name, int operations, Runnable work) {
        Micro.time(name, operations, work);
    }
}
