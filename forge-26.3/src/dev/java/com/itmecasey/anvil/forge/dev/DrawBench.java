package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.Occlusion;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/** Mob models and terrain meshes made both ways: the same bytes, and the time of each. */
final class DrawBench {
    private DrawBench() {
    }

    private static void report(boolean same, String text) {
        System.out.println("SELFTEST " + (same ? "PASS " : "FAIL ") + text);
    }

    /** Off and on in turn, so a busy PC hits both the same; the middle time of each. */
    private static void time(String name, int rounds, double per, Runnable work) {
        long[][] times = new long[2][rounds];
        for (int round = -rounds / 2; round < rounds; round++) {
            for (int on = 0; on < 2; on++) {
                DrawBatching.vertices = DrawBatching.terrain = DrawBatching.sorting = on == 1;
                long start = System.nanoTime();
                work.run();
                if (round >= 0) {
                    times[on][round] = System.nanoTime() - start;
                }
            }
        }
        DrawBatching.vertices = DrawBatching.terrain = DrawBatching.sorting = true;
        Arrays.sort(times[0]);
        Arrays.sort(times[1]);
        System.out.printf("BENCH paired %s off_us=%.3f on_us=%.3f%n", name, times[0][rounds / 2] / 1000.0 / per, times[1][rounds / 2] / 1000.0 / per);
    }

    private static byte[] bytes(ByteBuffer data) {
        byte[] bytes = new byte[data.remaining()];
        data.duplicate().get(bytes);
        return bytes;
    }

    /** The places the meshes keep, against the game's own tables. */
    static void places(Minecraft game) throws ReflectiveOperationException {
        if (!com.itmecasey.anvil.culling.Placed.class.isAssignableFrom(net.minecraft.client.renderer.chunk.CompiledSectionMesh.class)) {
            return;
        }
        int places = 0;
        int wrong = 0;
        var dispatcher = game.levelRenderer.sectionRenderDispatcher();
        List<Object> buffers = new ArrayList<>();
        for (var field : dispatcher.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            if (field.get(dispatcher) instanceof java.util.Map<?, ?> map) {
                for (Object value : map.values()) {
                    if (value.getClass().getSimpleName().equals("SectionUberBuffers")) {
                        for (String part : List.of("vertexBuffer", "indexBuffer")) {
                            var buffer = value.getClass().getDeclaredField(part);
                            buffer.setAccessible(true);
                            if (buffer.get(value) != null) {
                                buffers.add(buffer.get(value));
                            }
                        }
                    }
                }
            }
        }
        var table = com.mojang.blaze3d.vertex.UberGpuBuffer.class.getDeclaredField("allocationMap");
        table.setAccessible(true);
        for (Object buffer : buffers) {
            var map = (java.util.Map<?, ?>) table.get(buffer);
            places += map.size();
            for (var entry : map.entrySet()) {
                wrong += entry.getKey() instanceof com.itmecasey.anvil.culling.Placed placed && placed.anvil$place(buffer) == entry.getValue() ? 0 : 1;
                for (Object other : buffers) {
                    wrong += entry.getKey() instanceof com.itmecasey.anvil.culling.Placed placed && placed.anvil$place(other) == ((java.util.Map<?, ?>) table.get(other)).get(entry.getKey()) ? 0 : 1;
                }
            }
        }
        int ready = 0;
        for (Object buffer : buffers) {
            for (Object key : ((java.util.Map<?, ?>) table.get(buffer)).keySet()) {
                var mesh = (net.minecraft.client.renderer.chunk.SectionMesh) key;
                for (var layer : net.minecraft.client.renderer.chunk.ChunkSectionLayer.values()) {
                    var kept = ((com.itmecasey.anvil.culling.Placed) mesh).anvil$slice(layer);
                    ready += kept != null ? 1 : 0;
                    wrong += (kept == null || kept.equals(dispatcher.getRenderSectionSlice(mesh, layer))) && java.util.Objects.equals(((com.itmecasey.anvil.culling.Placed) mesh).anvil$draw(layer), mesh.getSectionDraw(layer)) ? 0 : 1;
                }
            }
        }
        report(places > 100 && ready > 100 && wrong == 0, "places of meshes (" + buffers.size() + " buffers, " + places + " places, " + ready + " finished answers, " + wrong + " wrong)");
    }

    private static int tint(net.minecraft.client.multiplayer.ClientLevel level, BlockPos pos, net.minecraft.world.level.ColorResolver resolver, int reach) {
        int red = 0;
        int green = 0;
        int blue = 0;
        int count = 0;
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (int z = -reach; z <= reach; z++) {
            for (int x = -reach; x <= reach; x++, count++) {
                next.set(pos.getX() + x, pos.getY(), pos.getZ() + z);
                int color = resolver.getColor(level.getBiome(next).value(), next.getX(), next.getZ());
                red += color >> 16 & 255;
                green += color >> 8 & 255;
                blue += color & 255;
            }
        }
        return red / count << 16 | green / count << 8 | blue / count;
    }

    /** Blended biome colors around the player, row by row as meshes ask for them and all over the place, against the plain sum. */
    static void tints(Minecraft game) {
        var level = game.level;
        int reach = game.options.biomeBlendRadius().get();
        Random random = new Random(6);
        BlockPos middle = game.player.blockPosition();
        var colors = List.of(net.minecraft.client.renderer.BiomeColors.GRASS_COLOR_RESOLVER, net.minecraft.client.renderer.BiomeColors.FOLIAGE_COLOR_RESOLVER, net.minecraft.client.renderer.BiomeColors.WATER_COLOR_RESOLVER);
        BlockPos[] spots = new BlockPos[40_000];
        for (int i = 0; i < spots.length; i++) {
            spots[i] = i < 30_000 ? new BlockPos(middle.getX() - 60 + i % 120, 64 + i / 15_000 * 16, middle.getZ() - 62 + i / 120 % 125)
                    : middle.offset(random.nextInt(240) - 120, random.nextInt(200) - 180, random.nextInt(240) - 120);
        }
        int wrong = 0;
        var kinds = new java.util.HashSet<Integer>();
        for (int i = 0; i < spots.length; i++) {
            int expected = tint(level, spots[i], colors.get(i % 3), reach);
            kinds.add(expected);
            wrong += (level.calculateBlockTint(spots[i], colors.get(i % 3)) & 0xFFFFFF) == expected ? 0 : 1;
        }
        report(kinds.size() > 8 && wrong == 0, "biome colors (" + spots.length + " blocks, " + kinds.size() + " colors, " + wrong + " wrong)");
        long[][] times = new long[2][15];
        int[] sum = new int[1];
        for (int round = 0; round < 15; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < 30_000; i++) {
                sum[0] += tint(level, spots[i], colors.get(0), reach);
            }
            long half = System.nanoTime();
            for (int i = 0; i < 30_000; i++) {
                sum[0] += level.calculateBlockTint(spots[i], colors.get(0));
            }
            times[0][round] = half - start;
            times[1][round] = System.nanoTime() - half;
        }
        Arrays.sort(times[0]);
        Arrays.sort(times[1]);
        System.out.printf("BENCH paired biome color per block off_us=%.3f on_us=%.3f (%d)%n", times[0][7] / 3e7, times[1][7] / 3e7, sum[0] & 1);
    }

    static void models() {
        List<ModelPart> parts = new ArrayList<>();
        for (var layer : LayerDefinitions.createRoots().values()) {
            parts.add(layer.bakeRoot());
        }
        var sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(Blocks.STONE.defaultBlockState()).particleMaterial().sprite();
        try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 24)) {
            Supplier<byte[]> draw = () -> {
                Random turn = new Random(17);
                BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                for (ModelPart part : parts) {
                    PoseStack pose = new PoseStack();
                    pose.translate(turn.nextFloat() * 60 - 30, turn.nextFloat() * 60, turn.nextFloat() * 60 - 30);
                    pose.rotate(new Quaternionf().rotationXYZ(turn.nextFloat() * 6, turn.nextFloat() * 6, turn.nextFloat() * 6));
                    if (turn.nextInt(3) == 0) {
                        pose.scale(turn.nextFloat() + 0.1F, -turn.nextFloat() - 0.1F, turn.nextFloat() + 0.1F);
                    }
                    part.render(pose, turn.nextBoolean() ? builder : new SpriteCoordinateExpander(builder, sprite), turn.nextInt(), turn.nextInt(), turn.nextInt());
                }
                try (MeshData mesh = builder.buildOrThrow()) {
                    return bytes(mesh.vertexBuffer());
                }
            };
            DrawBatching.vertices = false;
            byte[] slow = clean(draw.get());
            DrawBatching.vertices = true;
            byte[] fast = clean(draw.get());
            report(Arrays.equals(slow, fast), "mob models (" + parts.size() + " models, " + slow.length / 36 + " vertices, first difference " + Arrays.mismatch(slow, fast) + ")");
            time("mob models per 1000 vertices", 200, slow.length / 36 / 1000.0, () -> {
                BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                PoseStack pose = new PoseStack();
                for (ModelPart part : parts) {
                    part.render(pose, builder, 1, 2, 3);
                }
                builder.buildOrThrow().close();
            });
        }
    }

    /** Every way to write a vertex, in every format the game has. */
    static void formats() {
        Random random = new Random(3);
        int wrong = 0;
        int count = 0;
        for (var field : DefaultVertexFormat.class.getFields()) {
            try {
                if (!(field.get(null) instanceof VertexFormat format) || !format.contains("Position")) {
                    continue;
                }
                long seed = random.nextLong();
                for (PrimitiveTopology mode : PrimitiveTopology.values()) {
                    byte[][] made = new byte[2][];
                    for (int on = 0; on < 2; on++) {
                        DrawBatching.vertices = on == 1;
                        Random values = new Random(seed);
                        // Starts small, so the memory moves while writing.
                        try (ByteBufferBuilder memory = new ByteBufferBuilder(256)) {
                            BufferBuilder builder = new BufferBuilder(memory, mode, format);
                            for (int i = 0; i < 1200; i++) {
                                if (i % 3 == 0) {
                                    builder.addVertex(values.nextFloat(), values.nextFloat(), values.nextFloat(), values.nextInt(), values.nextFloat(), values.nextFloat(), values.nextInt(), values.nextInt(),
                                            values.nextFloat() * 3 - 1.5F, values.nextFloat() * 2 - 1, values.nextFloat() * 2 - 1);
                                    builder.setUv3(values.nextFloat(), values.nextFloat()).setLineWidth(values.nextFloat());
                                } else {
                                    builder.addVertex(values.nextFloat(), values.nextFloat(), values.nextFloat()).setUv(values.nextFloat(), values.nextFloat())
                                            .setUv1(values.nextInt(), values.nextInt()).setUv2(values.nextInt(), values.nextInt()).setNormal(values.nextFloat(), -values.nextFloat(), values.nextFloat()).setLineWidth(2).setUv3(values.nextFloat(), values.nextFloat());
                                    if (i % 3 == 1) {
                                        builder.setColor(values.nextInt(256), values.nextInt(256), values.nextInt(256), values.nextInt(256));
                                    } else {
                                        builder.setColor(values.nextInt());
                                    }
                                }
                            }
                            try (MeshData mesh = builder.buildOrThrow()) {
                                made[on] = bytes(mesh.vertexBuffer());
                            }
                        }
                    }
                    count++;
                    if (format.contains("Normal")) { // One byte of padding after it, never written.
                        int at = format.getElement("Normal").offset() + 3;
                        for (int i = at; at < format.getVertexSize() && i < made[0].length; i += format.getVertexSize()) {
                            made[0][i] = made[1][i] = 0;
                        }
                    }
                    if (made[0].length == 0 || !Arrays.equals(made[0], made[1])) {
                        System.out.println("BENCH format " + field.getName() + " " + mode + " first difference " + Arrays.mismatch(made[0], made[1]) + " size " + format.getVertexSize());
                        wrong++;
                    }
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        DrawBatching.vertices = true;
        report(wrong == 0 && count > 20, "vertex formats (" + count + " formats and modes, " + wrong + " wrong)");
    }

    /** The last byte of a vertex is padding the game never writes. */
    private static byte[] clean(byte[] vertices) {
        for (int i = 35; i < vertices.length; i += 36) {
            vertices[i] = 0;
        }
        return vertices;
    }

    /** Quads at random places, many of them equally far away. */
    static void sorting() {
        Random random = new Random(6);
        int wrong = 0;
        for (int round = 0; round < 300; round++) {
            int quads = round < 4 ? 20000 : 1 + random.nextInt(900);
            byte[][] made = new byte[2][];
            long seed = random.nextLong();
            VertexSorting sorting = round % 3 == 0 ? VertexSorting.ORTHOGRAPHIC_Z : VertexSorting.byDistance(random.nextFloat() * 16, random.nextFloat() * 16, random.nextFloat() * 16);
            for (int on = 0; on < 2; on++) {
                DrawBatching.sorting = on == 1;
                try (ByteBufferBuilder memory = new ByteBufferBuilder(4096); ByteBufferBuilder target = new ByteBufferBuilder(64)) {
                    try (MeshData mesh = quads(memory, quads, new Random(seed))) {
                        mesh.sortQuads(target, sorting);
                        made[on] = bytes(mesh.indexBuffer());
                    }
                }
            }
            if (made[0].length == 0 || !Arrays.equals(made[0], made[1])) {
                wrong++;
            }
        }
        DrawBatching.sorting = true;
        report(wrong == 0, "sorted quads (300 meshes, " + wrong + " wrong)");
        try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 20); ByteBufferBuilder target = new ByteBufferBuilder(1 << 20)) {
            try (MeshData mesh = quads(memory, 1000, new Random(1))) {
                MeshData.SortState state = mesh.sortQuads(target, VertexSorting.DISTANCE_TO_ORIGIN);
                time("sorting 1000 quads", 400, 1, () -> state.buildSortedIndexBuffer(target, VertexSorting.DISTANCE_TO_ORIGIN).close());
            }
        }
    }

    private static MeshData quads(ByteBufferBuilder memory, int count, Random random) {
        BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK);
        for (int i = 0; i < count; i++) {
            float x = random.nextInt(4) == 0 ? random.nextFloat() * 16 : random.nextInt(16);
            float y = random.nextInt(16);
            float z = random.nextInt(16);
            for (int corner = 0; corner < 4; corner++) {
                builder.addVertex(x + (corner >> 1), y, z + (corner & 1), 0, 0, 0, 0, 0, 0, 1, 0);
            }
        }
        return builder.buildOrThrow();
    }

    /** Walls with holes and loose blocks in the air: whatever counts as covered must be out of reach of every line from the eye. */
    static void covers(Minecraft game) {
        Random random = new Random(14);
        BlockPos corner = game.player.blockPosition().atY(100);
        int covered = 0;
        int asked = 0;
        int wrong = 0;
        for (int world = 0; world < 24; world++) {
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(23, 15, 15))) {
                int x = pos.getX() - corner.getX();
                boolean solid = world % 3 == 0 ? x == 8 && random.nextInt(30) != 0 : world % 3 == 1 ? x > 6 && x < 11 && random.nextInt(4) != 0 : x > 5 && x < 16 && random.nextInt(2) == 0;
                game.level.setBlock(pos, solid ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 16);
            }
            for (int i = 0; i < 400; i++) {
                Vec3 eye = new Vec3(corner.getX() + random.nextDouble() * 5, corner.getY() + 2 + random.nextDouble() * 12, corner.getZ() + 1 + random.nextDouble() * 14);
                double size = 0.5 + random.nextDouble() * 2;
                Vec3 low = new Vec3(corner.getX() + 11 + random.nextDouble() * 9, corner.getY() + 3 + random.nextDouble() * 9, corner.getZ() + 3 + random.nextDouble() * 9);
                AABB box = new AABB(low, low.add(size, 0.5 + random.nextDouble() * 2, size));
                Occlusion.beginFrame(game.level, eye);
                asked++;
                if (!Occlusion.covered(box)) {
                    continue;
                }
                covered++;
                for (int ray = 0; ray < 300; ray++) {
                    Vec3 to = new Vec3(Mth.lerp(random.nextDouble(), box.minX, box.maxX), Mth.lerp(random.nextDouble(), box.minY, box.maxY), Mth.lerp(random.nextDouble(), box.minZ, box.maxZ));
                    Vec3 bobbed = eye.add(random.nextDouble() * 0.2 - 0.1, random.nextDouble() * 0.2 - 0.1, random.nextDouble() * 0.2 - 0.1);
                    if (game.level.clip(new ClipContext(bobbed, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, game.player)).getType() == HitResult.Type.MISS) {
                        wrong++;
                        break;
                    }
                }
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(23, 15, 15))) {
            game.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 16);
        }
        // In the open, with the eye exactly on an edge, a side or a corner of the box or inside it.
        for (int i = 0; i < 125; i++) {
            Vec3 eye = Vec3.atLowerCornerOf(corner).add(5 + i % 5 * 0.5, 5 + i / 5 % 5 * 0.5, 5 + i / 25 * 0.5);
            Occlusion.beginFrame(game.level, eye);
            wrong += Occlusion.covered(new AABB(Vec3.atLowerCornerOf(corner).add(5.5, 5.5, 5.5), Vec3.atLowerCornerOf(corner).add(6.5, 6.5, 6.5))) ? 1 : 0;
        }
        Occlusion.endFrame();
        report(wrong == 0 && covered > asked / 20, "covered boxes (" + asked + " boxes, " + covered + " covered, " + wrong + " of them can be seen)");
    }

    static void graphs() {
        try {
            Class<?> plain = Unmixed.load(VisGraph.class);
            var opaque = plain.getMethod("setOpaque", BlockPos.class);
            var resolve = plain.getMethod("resolve");
            Random random = new Random(8);
            int wrong = 0;
            for (int i = 0; i < 4000; i++) {
                Object one = plain.getConstructor().newInstance();
                VisGraph two = new VisGraph();
                double share = random.nextDouble();
                int bend = 1 + random.nextInt(4);
                for (int at = 0; at < 4096; at++) {
                    boolean wall = i % 2 == 0 ? random.nextDouble() < share : (at & 15) / bend % 2 == 0 && random.nextInt(20) > 0 || (at >> 8) / bend % 3 == 0 && random.nextInt(30) > 0;
                    if (wall) {
                        BlockPos pos = new BlockPos(at & 15, at >> 8, at >> 4 & 15);
                        opaque.invoke(one, pos);
                        two.setOpaque(pos);
                    }
                }
                if (!resolve.invoke(one).toString().equals(two.resolve().toString())) {
                    wrong++;
                }
            }
            report(wrong == 0, "visibility graph (4000 sections, " + wrong + " wrong)");
        } catch (ReflectiveOperationException e) {
            e.printStackTrace();
            report(false, "visibility graph threw " + e);
        }
    }

    /** Hills, water, trees and a sprinkle of every block without a block entity, only in the client's copy of the world. */
    private static void landscape(Minecraft game, BlockPos middle) {
        List<BlockState> mixed = new ArrayList<>();
        for (var block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (!state.hasBlockEntity() && (mixed.isEmpty() || mixed.getLast().getBlock() != block || mixed.size() % 5 == 0) && mixed.size() < 20000) {
                    mixed.add(state);
                }
            }
        }
        Random random = new Random(12);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -56; x < 56; x++) {
            for (int z = -56; z < 56; z++) {
                int height = (int) (12 + 7 * Math.sin(x / 9.0) + 6 * Math.cos(z / 7.0) + random.nextInt(2));
                for (int y = 0; y < 30; y++) {
                    BlockState state = y < height - 3 ? Blocks.STONE.defaultBlockState() : y < height ? Blocks.DIRT.defaultBlockState() : y == height ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : y < 12 ? Blocks.WATER.defaultBlockState() : y == height + 1 && random.nextInt(3) == 0 ? Blocks.SHORT_GRASS.defaultBlockState()
                            : y > height + 4 && y < height + 8 && Math.sin(x / 4.0) * Math.sin(z / 4.0) > 0.4 ? Blocks.OAK_LEAVES.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    if (y > 0 && random.nextInt(25) == 0) {
                        state = mixed.get(random.nextInt(mixed.size()));
                    }
                    game.level.setBlock(pos.set(middle.getX() + x, middle.getY() + y, middle.getZ() + z), state, 0);
                }
            }
        }
        while (game.level.getChunkSource().getLightEngine().hasLightWork()) {
            game.level.getChunkSource().getLightEngine().runLightUpdates();
        }
    }

    /** Needs a world: builds the sections around the player. */
    static void terrain(Minecraft game) {
        var models = game.getModelManager();
        SectionCompiler compiler = new SectionCompiler(true, true, models.getBlockStateModelSet(), models.getFluidStateModelSet(), game.getBlockColors());
        landscape(game, new BlockPos(game.player.blockPosition().getX(), game.level.getMinY(), game.player.blockPosition().getZ()));
        RenderRegionCache cache = new RenderRegionCache();
        List<SectionPos> places = new ArrayList<>();
        List<RenderSectionRegion> regions = new ArrayList<>();
        SectionPos middle = SectionPos.of(game.player.blockPosition());
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = game.level.getMinSectionY(); y <= game.level.getMaxSectionY(); y++) {
                    SectionPos pos = SectionPos.of(middle.x() + x, y, middle.z() + z);
                    if (!game.level.getChunk(pos.x(), pos.z()).getSection(game.level.getSectionIndexFromSectionY(y)).hasOnlyAir()) {
                        places.add(pos);
                        regions.add(cache.createRegion(game.level, pos.asLong()));
                    }
                }
            }
        }
        VertexSorting sorting = VertexSorting.byDistance(0, 0, 0);
        try (SectionBufferBuilderPack buffers = new SectionBufferBuilderPack()) {
            int wrong = 0;
            long size = 0;
            for (int i = 0; i < places.size(); i++) {
                String[] seen = new String[2];
                byte[][] made = new byte[2][];
                for (int on = 0; on < 2; on++) {
                    DrawBatching.terrain = on == 1;
                    var results = compiler.compile(places.get(i), regions.get(i), sorting, buffers);
                    var all = new java.io.ByteArrayOutputStream();
                    results.renderedLayers.forEach((layer, mesh) -> {
                        all.write(layer.ordinal());
                        all.writeBytes(bytes(mesh.vertexBuffer()));
                    });
                    seen[on] = results.visibilitySet + " " + results.blockEntities;
                    made[on] = all.toByteArray();
                    results.release();
                    buffers.discardAll();
                }
                size += made[0].length;
                if (!Arrays.equals(made[0], made[1]) || !seen[0].equals(seen[1])) {
                    wrong++;
                }
            }
            DrawBatching.terrain = true;
            report(wrong == 0 && size > 0, "terrain meshes (" + places.size() + " sections, " + size / 28 + " vertices, " + wrong + " wrong)");
            time("terrain mesh per section", 24, places.size(), () -> {
                for (int i = 0; i < places.size(); i++) {
                    compiler.compile(places.get(i), regions.get(i), sorting, buffers).release();
                    buffers.discardAll();
                }
            });
        }
    }
}
