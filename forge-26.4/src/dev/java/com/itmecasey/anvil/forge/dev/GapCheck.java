package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.logic.Resting;
import com.itmecasey.anvil.logic.WirePower;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wires, things that lie still, and who is seen by whom, against the game's own way of working it out. */
final class GapCheck {
    private GapCheck() {
    }

    private static void clear(ServerLevel level, BlockPos corner, int size) {
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(size, size, size))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 816);
        }
    }

    /** Wires among every kind of block there is, other mods' too, across a chunk border. */
    static void wires(ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        RedstoneWireBlock wire = (RedstoneWireBlock) Blocks.REDSTONE_WIRE;
        Field field = RedstoneWireBlock.class.getDeclaredField("evaluator");
        field.setAccessible(true);
        Object evaluator = field.get(wire);
        Method incoming = RedstoneWireEvaluator.class.getDeclaredMethod("getIncomingWireSignal", Level.class, BlockPos.class);
        incoming.setAccessible(true);
        List<BlockState> sources = new ArrayList<>();
        List<BlockState> others = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block != wire && !(block instanceof EntityBlock)) {
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    (state.isSignalSource() ? sources : others).add(state);
                }
            }
        }
        sources.addAll(Blocks.COMPARATOR.getStateDefinition().getPossibleStates());
        Random random = new Random(41);
        int size = 9;
        int checked = 0;
        int wrong = 0;
        int powered = 0;
        for (int round = 0; round < 60; round++) {
            BlockPos corner = new BlockPos(11, round % 6 == 0 ? level.getMinY() : round % 6 == 1 ? level.getMaxY() - size : 135, 27);
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(size, size, size))) {
                int kind = random.nextInt(20);
                level.setBlock(pos, kind < 7 ? wire.defaultBlockState().setValue(RedstoneWireBlock.POWER, random.nextInt(16)) : kind < 9 ? sources.get(random.nextInt(sources.size()))
                        : kind < 11 ? others.get(random.nextInt(others.size())) : kind < 14 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 816);
            }
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(size, size, size))) {
                if (!level.getBlockState(pos).is(wire)) {
                    continue;
                }
                int blocks = wire.getBlockSignal(level, pos);
                int expected = blocks == 15 ? 15 : Math.max(blocks, (int) incoming.invoke(evaluator, level, pos));
                checked++;
                powered += expected > 0 && expected < 15 ? 1 : 0;
                wrong += WirePower.target(level, pos, wire) == expected ? 0 : 1;
            }
            clear(level, corner, size);
        }
        check.accept("wire power (" + checked + " wires, " + powered + " partly powered, " + sources.size() + " kinds of source, " + wrong + " wrong)", powered > 1000 && wrong == 0);
    }

    /** Remembered answers while blocks around the box change, against a new search every time. */
    static void resting(ServerLevel level, BiConsumer<String, Boolean> check) {
        BlockPos corner = new BlockPos(10, 138, 26); // Four chunks and two heights of sections.
        BlockState[] kinds = java.util.stream.Stream.of(Blocks.STONE, Blocks.STONE, Blocks.SOUL_SAND, Blocks.MUD, Blocks.STONE_SLAB, Blocks.OAK_FENCE, Blocks.COBBLESTONE_WALL, Blocks.SCAFFOLDING,
                Blocks.POWDER_SNOW, Blocks.SHULKER_BOX, Blocks.WATER, Blocks.LAVA, Blocks.BAMBOO, Blocks.POINTED_DRIPSTONE, Blocks.CHEST, Blocks.OAK_TRAPDOOR, Blocks.SHORT_GRASS).map(Block::defaultBlockState).toArray(BlockState[]::new);
        Random random = new Random(12);
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(11, 11, 11))) {
            level.setBlock(pos, random.nextInt(8) == 0 ? kinds[random.nextInt(kinds.length)] : Blocks.AIR.defaultBlockState(), 816);
        }
        int count = 400;
        ItemEntity[] things = new ItemEntity[count];
        Resting[] memories = new Resting[count];
        for (int i = 0; i < count; i++) {
            things[i] = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.STICK));
            memories[i] = new Resting();
            place(things[i], corner, random);
        }
        int wrong = 0;
        int remembered = 0;
        int touching = 0;
        int asked = 0;
        for (int round = 0; round < 300; round++) {
            for (int change = random.nextInt(4) == 0 ? 2 : 0; change > 0; change--) {
                level.setBlock(corner.offset(random.nextInt(12), random.nextInt(12), random.nextInt(12)), random.nextInt(4) == 0 ? kinds[random.nextInt(kinds.length)] : Blocks.AIR.defaultBlockState(), 816);
            }
            for (int i = 0; i < count; i++) {
                ItemEntity thing = things[i];
                if (random.nextInt(40) == 0) {
                    place(thing, corner, random);
                }
                AABB box = thing.getBoundingBox();
                asked += 3;
                boolean free = level.noCollision(thing, box);
                wrong += memories[i].noCollision(level, thing, box) == free ? 0 : 1;
                touching += free ? 0 : 1;
                AABB way = box.expandTowards(0, -0.04, 0);
                List<List<AABB>> shapes = new ArrayList<>();
                for (VoxelShape shape : level.getBlockCollisions(thing, way)) {
                    shapes.add(shape.toAabbs());
                }
                Object known = memories[i].colliders.recall(level, way, null);
                if (known == null) {
                    memories[i].colliders.keep(level, way, null, shapes);
                } else {
                    remembered++;
                    wrong += known.equals(shapes) ? 0 : 1;
                }
                Object support = level.findSupportingBlock(thing, way);
                known = memories[i].support.recall(level, way, thing.position());
                if (known == null) {
                    memories[i].support.keep(level, way, thing.position(), support);
                } else {
                    remembered++;
                    wrong += known.equals(support) ? 0 : 1;
                }
            }
        }
        clear(level, corner, 11);
        check.accept("things that lie still (" + asked + " questions, " + touching + " in blocks, " + remembered + " answers remembered, " + wrong + " wrong)", remembered > 10_000 && touching > 100 && wrong == 0);
    }

    private static void place(Entity thing, BlockPos corner, Random random) {
        thing.setPos(corner.getX() + 0.5 + random.nextDouble() * 11, corner.getY() + random.nextInt(11) + (random.nextInt(3) == 0 ? random.nextDouble() : random.nextInt(2) * 0.5), corner.getZ() + 0.5 + random.nextDouble() * 11);
    }

    /** One player all over the place: every entity must be shown to them exactly when the game's own rule says so. */
    @SuppressWarnings("unchecked")
    static void seen(MinecraftServer server, ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        Scene.run(server, "summon minecraft:item 20 -50 -20 {Item:{id:\"minecraft:stick\",count:1},NoGravity:1b,Passengers:[{id:\"minecraft:armor_stand\",Passengers:[{id:\"minecraft:cow\"}]}]}",
                "summon minecraft:experience_orb 24 -50 -20 {Value:3s}", "summon minecraft:minecart 28 -50 -20 {Passengers:[{id:\"minecraft:ghast\"}]}");
        ServerPlayer player = Players.visitor(server);
        var map = level.getChunkSource().chunkMap;
        Field entities = map.getClass().getDeclaredField("entityMap");
        entities.setAccessible(true);
        Field pending = player.connection.chunkSender.getClass().getDeclaredField("pendingChunks");
        pending.setAccessible(true);
        Random random = new Random(5);
        int checked = 0;
        int shown = 0;
        int wrong = 0;
        for (int round = 0; round < 400; round++) {
            player.absSnapTo(random.nextInt(600) - 270 + 0.5, -50, random.nextInt(600) - 270 + 0.5, 0, 0);
            level.getChunkSource().move(player);
            ((java.util.Collection<?>) pending.get(player.connection.chunkSender)).clear();
            for (Object tracked : ((java.util.Map<?, Object>) entities.get(map)).values()) {
                Entity entity = (Entity) get(tracked, "entity");
                if (entity == player) {
                    continue;
                }
                Method update = tracked.getClass().getDeclaredMethod("updatePlayer", ServerPlayer.class);
                update.setAccessible(true);
                update.invoke(tracked, player);
                int range = (int) get(tracked, "range");
                for (Entity rider : riders(entity, new ArrayList<>())) {
                    range = Math.max(range, rider.getType().clientTrackingRange() * 16);
                }
                double x = player.getX() - entity.getX();
                double z = player.getZ() - entity.getZ();
                double reach = Math.min(server.getScaledTrackingDistance(range), Math.clamp(player.requestedViewDistance(), 2, server.getPlayerList().getViewDistance()) * 16);
                boolean expected = x * x + z * z <= reach * reach && entity.broadcastToPlayer(player) && player.getChunkTrackingView().contains(entity.chunkPosition().x(), entity.chunkPosition().z());
                checked++;
                shown += expected ? 1 : 0;
                wrong += ((Set<Object>) get(tracked, "seenBy")).contains(player.connection) == expected ? 0 : 1;
            }
        }
        check.accept("who is shown (" + checked + " questions, " + shown + " shown, " + wrong + " wrong)", shown > checked / 50 && shown < checked && wrong == 0);
    }

    /** Chunks far away come and go; every answer against the chunk map itself. */
    static void chunks(ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        var source = level.getChunkSource();
        Method update = source.getClass().getDeclaredMethod("runDistanceManagerUpdates");
        update.setAccessible(true);
        Method visible = source.chunkMap.getClass().getDeclaredMethod("getVisibleChunkIfPresent", long.class);
        visible.setAccessible(true);
        Random random = new Random(77);
        int checked = 0;
        int there = 0;
        int wrong = 0;
        for (int round = 0; round < 150; round++) {
            // 32 apart, so different chunks meet in the same slot.
            int cx = 200 + random.nextInt(3) * 32 + random.nextInt(4);
            int cz = 200 + random.nextInt(3) * 32 + random.nextInt(4);
            level.setChunkForced(cx, cz, random.nextInt(5) < 3);
            if (random.nextInt(3) > 0) {
                update.invoke(source);
            }
            for (int i = 0; i < 600; i++) {
                int x = 198 + random.nextInt(3) * 32 + random.nextInt(8);
                int z = 198 + random.nextInt(3) * 32 + random.nextInt(8);
                boolean now = random.nextBoolean();
                var given = now ? source.getChunkNow(x, z) : source.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                var holder = (net.minecraft.server.level.ChunkHolder) visible.invoke(source.chunkMap, net.minecraft.world.level.ChunkPos.pack(x, z));
                var expected = holder == null ? null : holder.getChunkIfPresent(net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
                checked++;
                there += expected != null ? 1 : 0;
                wrong += given == expected ? 0 : 1;
            }
        }
        for (long pos : level.getForceLoadedChunks().toLongArray()) {
            if (net.minecraft.world.level.ChunkPos.getX(pos) >= 198) {
                level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(pos), net.minecraft.world.level.ChunkPos.getZ(pos), false);
            }
        }
        check.accept("loaded chunks (" + checked + " questions, " + there + " loaded, " + wrong + " wrong)", there > checked / 50 && there < checked && wrong == 0);
    }

    private static Object get(Object of, String name) throws ReflectiveOperationException {
        Field field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    private static List<Entity> riders(Entity entity, List<Entity> into) {
        for (Entity rider : entity.getPassengers()) {
            into.add(rider);
            riders(rider, into);
        }
        return into;
    }
}
