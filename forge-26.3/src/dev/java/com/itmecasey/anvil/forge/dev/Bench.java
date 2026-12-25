package com.itmecasey.anvil.forge.dev;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/**
 * Server baseline (ANVIL_BENCH=1): builds a fixed scene, warms up, times ticks, dumps the heap and stops the server.
 * ANVIL_BENCH=redstone: redstone alone, then with dropped items. ANVIL_BENCH=players: 20 players at 20 ticks per second. Both only time and record.
 */
public final class Bench {
    /** ANVIL_QUICK: only the mob, path and explosion times, for repeating them often. */
    private static final boolean QUICK = System.getenv("ANVIL_QUICK") != null;
    private static final String MODE = System.getenv("ANVIL_BENCH");
    private static final boolean PLAYERS = "players".equals(MODE);
    private static final boolean REDSTONE = "redstone".equals(MODE);
    private static final boolean RECIPES = "recipes".equals(MODE);
    private static final int WARMUP = QUICK ? 300 : PLAYERS ? 1200 : 600;
    private static final int SAMPLES = QUICK ? 100 : 1200;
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
            if (PLAYERS) {
                Players.join(server);
                tick = 0;
                return;
            }
            Scene.run(server, "forceload add -64 -64 127 127");
            if (REDSTONE) {
                Scene.run(server, "forceload add 128 -64 143 127", "gamerule minecraft:spawn_mobs false");
                Scene.redstone(server);
            } else if (RECIPES) {
                Scene.run(server, "gamerule minecraft:spawn_mobs false");
                Recipes.furnaces(server, 0);
            } else {
                Scene.crowded(server);
            }
            tick = 0;
            // As fast as it can go: the time per tick is what counts, not 20 per second.
            server.tickRateManager().requestGameToSprint(100_000);
        });
        TickEvent.ServerTickEvent.Pre.BUS.addListener((TickEvent.ServerTickEvent.Pre event) -> {
            if (tick == 600 && PLAYERS) {
                Players.build(server);
            }
            if (tick == WARMUP && (PLAYERS || REDSTONE || RECIPES)) {
                Players.measure();
                Recorder.start();
            }
            start = System.nanoTime();
            if (tick >= 0 && REDSTONE) { // Wires change at once, so this is part of the tick.
                Scene.pulse(server, tick);
            }
            if (tick >= 0 && PLAYERS) { // The game does this for every movement packet, before the tick.
                Players.move(tick);
            }
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener((TickEvent.ServerTickEvent.Post event) -> {
            if (tick < 0) {
                return;
            }
            if (tick >= WARMUP && tick < WARMUP + SAMPLES) {
                TIMES[tick - WARMUP] = System.nanoTime() - start;
            }
            if (++tick == WARMUP + SAMPLES) {
                if (PLAYERS || REDSTONE || RECIPES) {
                    scene();
                } else {
                    report(server);
                }
            }
        });
    }

    private static boolean dropped;
    private static int stage;

    private static void scene() {
        String name = PLAYERS ? "players" : RECIPES ? Recipes.STAGES.get(stage) : dropped ? "drops" : "redstone";
        Recorder.stop(name);
        times(name + " ");
        if (PLAYERS) {
            Players.report(server, SAMPLES);
        } else if (RECIPES) {
            if (++stage < Recipes.STAGES.size()) {
                Recipes.furnaces(server, stage);
                tick = 0;
                return;
            }
            Recipes.crafting(server);
        } else if (!dropped) {
            dropped = true;
            Scene.drops(server);
            tick = 0;
            return;
        } else {
            int items = 0;
            for (var entity : server.overworld().getAllEntities()) {
                items += entity instanceof net.minecraft.world.entity.item.ItemEntity ? 1 : 0;
            }
            System.out.println("BENCH items=" + items);
        }
        System.out.println("BENCH DONE");
        tick = -1;
        server.halt(false);
    }

    private static void times(String name) {
        long[] sorted = TIMES.clone();
        Arrays.sort(sorted);
        System.out.printf("BENCH %smspt_mean=%.2f mspt_p50=%.2f mspt_p95=%.2f mspt_p99=%.2f%n", name,
                Arrays.stream(sorted).average().orElse(0) / 1e6, sorted[SAMPLES / 2] / 1e6,
                sorted[SAMPLES * 95 / 100] / 1e6, sorted[SAMPLES * 99 / 100] / 1e6);
    }

    private static void report(MinecraftServer server) {
        times("");
        int entities = 0;
        for (var ignored : server.overworld().getAllEntities()) {
            entities++;
        }
        System.out.println("BENCH entities=" + entities + " hopper_at_origin=" + server.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -59, 0)).is(net.minecraft.world.level.block.Blocks.HOPPER));
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(block -> block.getStateDefinition().getPossibleStates().size() >= 1000)
                .forEach(block -> System.out.println("BENCH states " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block)
                        + " " + block.getStateDefinition().getPossibleStates().size()));
        if (QUICK) {
            if (System.getenv("ANVIL_QUICK").startsWith("light")) {
                LightCheck.bench(server.overworld());
            } else if (System.getenv("ANVIL_QUICK").equals("move")) {
                MoveCheck.bench(server.overworld());
            } else {
                MobCheck.bench(server, server.overworld());
            }
            System.out.println("BENCH DONE");
            tick = -1;
            server.halt(false);
            return;
        }
        Micro.run(server);
        System.gc();
        System.out.println("BENCH heap_used_mb=" + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576);
        if (System.getenv("ANVIL_BENCH_HEAP") != null) {
            try {
                ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(System.getenv("ANVIL_BENCH_OUT") + "/heap.hprof", true);
            } catch (java.io.IOException e) {
                e.printStackTrace();
            }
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
