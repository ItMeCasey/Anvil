package com.itmecasey.anvil.forge.dev;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/** Server baseline (ANVIL_BENCH=1): builds a fixed scene, warms up, times ticks, dumps the heap and stops the server. */
public final class Bench {
    private static final int WARMUP = 1200;
    private static final int SAMPLES = 2400;
    private static final long[] TIMES = new long[SAMPLES];
    private static int tick = -1;
    private static long start;
    private static MinecraftServer server;

    private Bench() {
    }

    public static void install() {
        ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> {
            System.out.println("BENCH startup_ms=" + ManagementFactory.getRuntimeMXBean().getUptime());
            server = event.getServer();
            scene(server);
            tick = 0;
        });
        TickEvent.ServerTickEvent.Pre.BUS.addListener((TickEvent.ServerTickEvent.Pre event) -> start = System.nanoTime());
        TickEvent.ServerTickEvent.Post.BUS.addListener((TickEvent.ServerTickEvent.Post event) -> {
            if (tick < 0) {
                return;
            }
            if (tick >= WARMUP && tick < WARMUP + SAMPLES) {
                TIMES[tick - WARMUP] = System.nanoTime() - start;
            }
            if (++tick == WARMUP + SAMPLES) {
                report(server);
            }
        });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Flat world, grass at y=-61. */
    private static void scene(MinecraftServer server) {
        run(server, "forceload add -64 -64 127 127");
        // 1024 hoppers feeding chests (half get items), 1024 idle hoppers, 1024 furnaces
        run(server, "fill 0 -60 0 31 -60 31 minecraft:chest");
        run(server, "fill 0 -59 0 31 -59 31 minecraft:hopper");
        run(server, "fill 0 -59 40 31 -59 71 minecraft:hopper");
        run(server, "fill 40 -60 0 71 -60 31 minecraft:furnace");
        for (int x = 0; x < 32; x += 2) {
            for (int z = 0; z < 32; z++) {
                run(server, "item replace block " + x + " -59 " + z + " container.0 with minecraft:cobblestone 64");
            }
        }
        // 400 animals crowded into four walled pens, the collision hot path
        String[] mobs = {"cow", "sheep", "pig", "villager"};
        for (int pen = 0; pen < 4; pen++) {
            int x = -48 + pen * 14;
            run(server, "fill " + x + " -60 -48 " + (x + 11) + " -59 -37 minecraft:stone_bricks hollow");
            run(server, "fill " + (x + 1) + " -60 -47 " + (x + 10) + " -59 -38 minecraft:air");
            for (int i = 0; i < 100; i++) {
                run(server, "summon minecraft:" + mobs[pen] + " " + (x + 2 + i % 8) + " -60 " + (-46 + i / 16) + " {PersistenceRequired:1b}");
            }
        }
    }

    private static void report(MinecraftServer server) {
        long[] sorted = TIMES.clone();
        Arrays.sort(sorted);
        System.out.printf("BENCH mspt_mean=%.2f mspt_p50=%.2f mspt_p95=%.2f mspt_p99=%.2f%n",
                Arrays.stream(sorted).average().orElse(0) / 1e6, sorted[SAMPLES / 2] / 1e6,
                sorted[SAMPLES * 95 / 100] / 1e6, sorted[SAMPLES * 99 / 100] / 1e6);
        int entities = 0;
        for (var ignored : server.overworld().getAllEntities()) {
            entities++;
        }
        System.out.println("BENCH entities=" + entities + " hopper_at_origin=" + server.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -59, 0)).is(net.minecraft.world.level.block.Blocks.HOPPER));
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(block -> block.getStateDefinition().getPossibleStates().size() >= 1000)
                .forEach(block -> System.out.println("BENCH states " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block)
                        + " " + block.getStateDefinition().getPossibleStates().size()));
        System.gc();
        System.out.println("BENCH heap_used_mb=" + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576);
        try {
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class)
                    .dumpHeap(System.getenv("ANVIL_BENCH_OUT") + "/heap.hprof", true);
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
        try {
            String histogram = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                    new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                    new Object[] {new String[0]}, new String[] {String[].class.getName()});
            java.nio.file.Files.writeString(java.nio.file.Path.of(System.getenv("ANVIL_BENCH_OUT"), "histogram.txt"), histogram);
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.out.println("BENCH DONE");
        tick = -1;
        server.halt(false);
    }
}
