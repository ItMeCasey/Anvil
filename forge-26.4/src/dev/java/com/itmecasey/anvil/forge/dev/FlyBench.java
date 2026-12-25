package com.itmecasey.anvil.forge.dev;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugFact;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;

/** ANVIL_BENCH=fly on a client: flying 30 blocks per second over new land, back over the same land, and turning on the spot. One recording for each. */
final class FlyBench {
    private static final int[] TICKS = {400, 800, 200, 800, 400};
    private static final String[] NAMES = {null, "new_land", null, "known_land", "turning"};
    private static final double SPEED = 1.5;
    private static final long[] TIMES = new long[200_000];
    private static int frames;
    private static long last;
    private static long landThere;
    private static long landWanted;
    private static int part = -1;
    private static int tick;
    private static long cpuStart;
    private static boolean loaded;
    private static int asked;

    private FlyBench() {
    }

    static void install() {
        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        TickEvent.RenderTickEvent.Post.BUS.addListener((TickEvent.RenderTickEvent.Post event) -> {
            long now = System.nanoTime(); // From frame to frame, so waiting for the graphics card and ticks are in it.
            if (part >= 0 && part < NAMES.length && NAMES[part] != null && frames < TIMES.length) {
                TIMES[frames++] = now - last;
            }
            last = now;
        });
    }

    private static void tick(Minecraft game) {
        if (!loaded && game.gui.overlay() == null) {
            loaded = true;
            System.out.println("BENCH loaded_ms=" + ManagementFactory.getRuntimeMXBean().getUptime());
        }
        if (game.player == null || game.getSingleplayerServer() == null) {
            if (loaded && game.gui.screen() != null && ++asked % 40 == 0) {
                ClientBench.passWarning(game);
            }
            return;
        }
        if (part < 0) {
            MinecraftServer server = game.getSingleplayerServer();
            server.execute(() -> Scene.run(server, "gamemode spectator @a", "time set noon", "weather clear", "gamerule minecraft:advance_time false",
                    "gamerule minecraft:advance_weather false", "tp @a 5000.5 150 5000.5 -90 20"));
            System.out.println("BENCH gpu=" + com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo());
            part = 0;
            return;
        }
        if (part == NAMES.length) {
            return;
        }
        var player = game.player;
        if (part == 1 || part == 3) {
            double way = SPEED * (part == 1 ? tick : TICKS[1] - tick);
            player.setPos(5000.5 + way, 150, 5000.5);
            player.setYRot((part == 1 ? -90 : 90) + (float) Math.sin(tick / 25.0) * 40);
            player.setXRot(20);
        } else if (part == 4) {
            player.setYRot(player.getYRot() + 9);
        }
        for (int x = -10; x <= 10; x++) { // How much of the land around the player has arrived.
            for (int z = -10; z <= 10; z++) {
                landWanted++;
                landThere += game.level.getChunkSource().hasChunk(player.chunkPosition().x() + x, player.chunkPosition().z() + z) ? 1 : 0;
            }
        }
        if (tick % 200 == 0) {
            System.out.println("BENCH at " + player.blockPosition().toShortString() + " " + sections(game));
        }
        if (++tick >= TICKS[part]) {
            if (NAMES[part] != null) {
                report(game);
            }
            tick = 0;
            if (++part == NAMES.length) {
                System.out.println("BENCH DONE");
                game.stop();
            } else if (NAMES[part] != null) {
                frames = 0;
                landThere = 0;
                landWanted = 0;
                cpuStart = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
                Recorder.start();
            }
        }
    }

    private static void report(Minecraft game) {
        double cpu = (ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - cpuStart) / 1e6 / frames;
        Recorder.stop(NAMES[part]);
        long[] sorted = Arrays.copyOf(TIMES, frames);
        Arrays.sort(sorted);
        System.out.printf("BENCH fly=%s frames=%d cpu_ms=%.3f frame_ms_mean=%.3f p50=%.3f p95=%.3f p99=%.3f max=%.1f over_50ms=%d land_loaded=%d%% sections=%s%n", NAMES[part], frames, cpu,
                Arrays.stream(sorted).average().orElse(0) / 1e6, sorted[frames / 2] / 1e6, sorted[frames * 95 / 100] / 1e6, sorted[frames * 99 / 100] / 1e6, sorted[frames - 1] / 1e6,
                Arrays.stream(sorted).filter(time -> time > 50_000_000).count(), landThere * 100 / landWanted, sections(game));
        if (part == 1 || part == NAMES.length - 1) { // Never right before another timed part.
            try {
                DrawBench.places(game);
                DrawBench.tints(game);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        frames = 0;
    }

    private static String sections(Minecraft game) {
        StringBuilder text = new StringBuilder();
        game.levelExtractor.sectionStatistics((name, fact) -> {
            DebugFact shown = new DebugFact();
            fact.accept(shown);
            text.append(name).append(": ").append(shown.result().getString()).append("; ");
        });
        return text.toString();
    }
}
