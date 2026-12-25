package com.itmecasey.anvil.forge.dev;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

/** Times the live game methods on the finished scene. The best of many rounds, so other programs on the PC hardly matter. */
final class Micro {
    private static final int ROUNDS = 60;
    private static long sink;

    private Micro() {
    }

    static void keep(Object result) {
        sink += result == null ? 1 : result.hashCode() & 1;
    }

    static void time(String name, int operations, Runnable work) {
        long best = Long.MAX_VALUE;
        long end = System.nanoTime() + 4_000_000_000L;
        for (int round = 0; round < ROUNDS || round < ROUNDS * 20 && System.nanoTime() < end - 2_500_000_000L; round++) {
            long start = System.nanoTime();
            work.run();
            best = Math.min(best, System.nanoTime() - start);
            if (System.nanoTime() > end) {
                break;
            }
        }
        System.out.printf("BENCH micro %s ns=%.0f%n", name, best / (double) operations);
    }

    static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<Entity> mobs = new ArrayList<>();
        level.getAllEntities().forEach(entity -> {
            if (entity instanceof net.minecraft.world.entity.LivingEntity) {
                mobs.add(entity);
            }
        });
        List<AABB> boxes = mobs.stream().map(mob -> mob.getBoundingBox().expandTowards(0.1, -0.08, 0.1)).toList();
        time("logic.entity_lookup", mobs.size(), () -> {
            for (int i = 0; i < mobs.size(); i++) {
                sink += level.getEntityCollisions(mobs.get(i), boxes.get(i)).size();
            }
        });
        time("logic.block_collision", mobs.size(), () -> {
            for (int i = 0; i < mobs.size(); i++) {
                for (var shape : level.getBlockCollisions(mobs.get(i), boxes.get(i))) {
                    sink += shape.hashCode();
                }
            }
        });
        PoiManager poi = level.getPoiManager();
        time("logic.poi_search", 20, () -> {
            for (int i = 0; i < 20; i++) {
                sink += poi.getInRange(type -> true, new BlockPos(-40 + i * 7, -60, 20), 48, PoiManager.Occupancy.HAS_SPACE).count();
            }
        });
        hoppers(level, "logic.hopper_sleep.empty", 40, 0);
        hoppers(level, "logic.hopper_sleep.over_chest", 0, 1);
        LevelTicks<Integer> ticks = new LevelTicks<>(chunk -> true);
        for (int i = 0; i < 2000; i++) {
            LevelChunkTicks<Integer> container = new LevelChunkTicks<>();
            ticks.addContainer(new ChunkPos(i % 50, i / 50), container);
            ticks.schedule(new ScheduledTick<>(1, new BlockPos(i % 50 * 16, 0, i / 50 * 16), 1000 + i, TickPriority.NORMAL, i));
        }
        time("logic.scheduled_ticks", 100, () -> {
            for (int i = 0; i < 100; i++) {
                ticks.tick(i, 65536, (pos, type) -> sink++);
            }
        });
        List<LevelChunk> grass = new ArrayList<>();
        for (int x = -4; x < 0; x++) {
            for (int z = 2; z < 6; z++) {
                grass.add(level.getChunk(x, z));
            }
        }
        time("logic.random_ticks", grass.size() * 100, () -> grass.forEach(chunk -> level.tickChunk(chunk, 100)));
        // A source block on a wide floor: the search for a drop walks as far as it can.
        try {
            var search = net.minecraft.world.level.material.FlowingFluid.class.getDeclaredMethod("getSpread", ServerLevel.class, BlockPos.class, BlockState.class);
            search.setAccessible(true);
            BlockState source = Blocks.WATER.defaultBlockState();
            for (BlockPos center : new BlockPos[] {new BlockPos(100, -59, 20), new BlockPos(100, -59, 28)}) {
                time("logic.fluid_spread." + (center.getZ() == 28 ? "near_edge" : "open_floor"), 20, () -> {
                    try {
                        for (int i = 0; i < 20; i++) {
                            sink += ((java.util.Map<?, ?>) search.invoke(net.minecraft.world.level.material.Fluids.WATER, level, center, source)).size();
                        }
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                });
            }
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
        ChunkPos village = new ChunkPos(5, 5);
        BlockPos barrel = new BlockPos(80, -60, 80);
        time("network.poi_saving", 1, () -> {
            poi.remove(barrel);
            poi.add(barrel, net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(Blocks.BARREL.defaultBlockState()).orElseThrow());
            poi.flush(village);
        });
        MoveCheck.bench(level);
        MobCheck.bench(server, level);
        for (int size : new int[] {200, 2000, 60000}) {
            packets(size);
        }
        System.out.println("BENCH sink=" + (sink == 0 ? 0 : 1));
    }

    private static void hoppers(ServerLevel level, String name, int zStart, int xStart) {
        List<HopperBlockEntity> hoppers = new ArrayList<>();
        for (int x = xStart; x < 32; x += 2) {
            for (int z = zStart; z < zStart + 32; z++) {
                if (level.getBlockEntity(new BlockPos(x, -59, z)) instanceof HopperBlockEntity hopper) {
                    hoppers.add(hopper);
                }
            }
        }
        time(name, Math.max(1, hoppers.size()), () -> {
            for (HopperBlockEntity hopper : hoppers) {
                HopperBlockEntity.pushItemsTick(level, hopper.getBlockPos(), hopper.getBlockState(), hopper);
            }
        });
    }

    private static void packets(int size) {
        Random random = new Random(1);
        byte[] data = new byte[size];
        for (int i = 0; i < size; i++) {
            data[i] = (byte) (random.nextInt(4) == 0 ? random.nextInt() : i / 16);
        }
        EmbeddedChannel out = new EmbeddedChannel(new CompressionEncoder(256));
        EmbeddedChannel in = new EmbeddedChannel(new CompressionDecoder(256, true));
        out.config().setAllocator(PooledByteBufAllocator.DEFAULT);
        in.config().setAllocator(PooledByteBufAllocator.DEFAULT);
        com.sun.management.ThreadMXBean memory = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        Runnable trip = () -> {
            for (int i = 0; i < 50; i++) {
                ByteBuf packet = PooledByteBufAllocator.DEFAULT.directBuffer(size).writeBytes(data);
                out.writeOutbound(packet);
                in.writeInbound((ByteBuf) out.readOutbound());
                ByteBuf result = in.readInbound();
                sink += result.readableBytes();
                result.release();
            }
        };
        time("network.compression." + size, 50, trip);
        long before = memory.getCurrentThreadAllocatedBytes();
        trip.run();
        System.out.println("BENCH alloc network.compression." + size + " bytes=" + (memory.getCurrentThreadAllocatedBytes() - before) / 50);
        out.finishAndReleaseAll();
        in.finishAndReleaseAll();
    }
}
