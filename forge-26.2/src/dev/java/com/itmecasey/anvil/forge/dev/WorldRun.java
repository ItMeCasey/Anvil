package com.itmecasey.anvil.forge.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/** ANVIL_BENCH=world: machines run from a fixed seed; prints a hash of every block and container, to compare a run with Anvil off and one with it on. */
public final class WorldRun {
    private static final int SETTLE = 60;
    private static int tick = -1;
    private static MinecraftServer server;

    private WorldRun() {
    }

    public static void install() {
        ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            System.out.println("WORLDRUN methods added=" + Added.count());
            Scene.run(server, "gamerule minecraft:random_tick_speed 0", "gamerule minecraft:block_drops false", "gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_weather false", "gamerule minecraft:advance_time false", "forceload add 0 0 111 111");
            tick = 0;
            server.tickRateManager().requestGameToSprint(100_000);
        });
        // The game visits chunks in the order they happened to load, so two vanilla runs differ. Here the order and the random values are fixed.
        TickEvent.ServerTickEvent.Pre.BUS.addListener((TickEvent.ServerTickEvent.Pre event) -> {
            if (tick >= 0) {
                seed(tick * 2L);
            }
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener((TickEvent.ServerTickEvent.Post event) -> {
            if (tick < 0 || tick < SETTLE && !ready()) {
                return;
            }
            {
                seed(tick * 2L + 1);
                int step = ++tick - SETTLE;
                if (step == 0) {
                    Scene.machines(server);
                    Scene.loose(server);
                } else if (step > 0) {
                    for (int x = 0; x < 7; x++) {
                        for (int z = 0; z < 7; z++) {
                            server.overworld().tickChunk(server.overworld().getChunk(x, z), 60);
                        }
                    }
                    Scene.machineStep(server, step);
                    Scene.looseStep(server, step);
                    seedEntities();
                    if (step <= 200) {
                        changes(step);
                    }
                    if (step % (step < 200 ? 20 : 100) == 0) {
                        report(step);
                    }
                    if (step == 1200) {
                        System.out.println("BENCH DONE");
                        tick = -1;
                        server.halt(false);
                    }
                }
            }
        });
    }

    /** Block and fluid ticks wait until a chunk's entities are loaded, which happens in the background. */
    private static boolean ready() {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                if (!server.overworld().isPositionTickingWithEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void seed(long seed) {
        server.overworld().getRandom().setSeed(seed);
        try {
            java.lang.reflect.Field position = net.minecraft.world.level.Level.class.getDeclaredField("randValue");
            position.setAccessible(true);
            position.setInt(server.overworld(), (int) (seed * 0x9E3779B9L));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final java.util.Set<Integer> SEEDED = new java.util.HashSet<>();

    /** Every entity has random values of its own, which differ from run to run. */
    private static void seedEntities() {
        try {
            java.lang.reflect.Field random = Entity.class.getDeclaredField("random");
            random.setAccessible(true);
            int number = 0;
            for (Entity entity : server.overworld().getAllEntities()) {
                number++;
                if (SEEDED.add(entity.getId())) {
                    ((net.minecraft.util.RandomSource) random.get(entity)).setSeed(number * 31L + tick);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final java.util.Map<BlockPos, BlockState> LAST = new java.util.HashMap<>();

    /** Every block that changed in this tick, so the first difference between two runs can be found. */
    private static void changes(int step) {
        for (BlockPos pos : BlockPos.betweenClosed(0, -64, 0, 111, -50, 111)) {
            BlockState state = server.overworld().getBlockState(pos);
            if (step == 1 || LAST.get(pos) != state) {
                LAST.put(pos.immutable(), state);
                if (step > 1) {
                    System.out.println("CHANGE " + step + " " + pos.toShortString() + " " + state);
                }
            }
        }
    }

    private static void report(int step) {
        ServerLevel level = server.overworld();
        long blocks = 0;
        long containers = 0;
        int blockEntities = 0;
        StringBuilder detail = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(0, -64, 0, 111, -50, 111)) {
            BlockState state = level.getBlockState(pos);
            blocks = blocks * 31 + net.minecraft.world.level.block.Block.getId(state);
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null) {
                blockEntities++;
                String data = blockEntity.saveWithFullMetadata(level.registryAccess()).toString();
                containers = containers * 31 + data.hashCode();
                if (step == 1200) {
                    detail.append("WORLDBE ").append(data).append('\n');
                }
            }
        }
        long items = 0;
        long loose = 0;
        int orbs = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof ItemEntity item) {
                items += item.getItem().getCount();
            } else if (entity instanceof net.minecraft.world.entity.ExperienceOrb) {
                orbs++;
            }
            loose = loose * 31 + (entity.position() + " " + entity.getDeltaMovement() + " " + entity.onGround() + " " + entity.tickCount + " " + entity.getRemainingFireTicks()).hashCode();
        }
        long light = light(level);
        System.out.println("WORLD tick=" + step + " blocks=" + Long.toHexString(blocks) + " containers=" + Long.toHexString(containers)
                + " count=" + blockEntities + " items=" + items + " orbs=" + orbs + " loose=" + Long.toHexString(loose) + " light=" + Long.toHexString(light) + " random=" + Long.toHexString(peek(level)));
        System.out.print(detail);
    }

    /** Every light value, once the light thread has caught up with this tick. */
    private static long light(ServerLevel level) {
        var engine = level.getChunkSource().getLightEngine();
        var done = new java.util.ArrayList<java.util.concurrent.CompletableFuture<?>>();
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                done.add(engine.waitForPendingTasks(x, z));
            }
        }
        while (!done.stream().allMatch(java.util.concurrent.CompletableFuture::isDone)) {
            engine.tryScheduleUpdate();
            Thread.onSpinWait();
        }
        long hash = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, -64, 0, 111, -30, 111)) {
            hash = hash * 31 + level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) * 16 + level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
        }
        return hash;
    }

    /** The next value of the level's random generator, without using it up. */
    private static long peek(ServerLevel level) {
        try {
            java.lang.reflect.Field position = net.minecraft.world.level.Level.class.getDeclaredField("randValue");
            position.setAccessible(true);
            return position.getInt(level) & 0xffffffffL;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
