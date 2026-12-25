package com.itmecasey.anvil.forge.dev;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;

/**
 * Client benchmark (ANVIL_BENCH=1): opens the prepared world, builds one view after another, and prints the CPU time per frame for each.
 * Views without random movement are saved as pictures, so a run with Anvil can be compared pixel by pixel with one without.
 */
public final class ClientBench {
    private static final int SETTLE_TICKS = 50;
    private static final int FRAMES = 500;
    private static final int PAIRS = 600;
    private static final long[][] PAIR_TIMES = new long[2][PAIRS];
    private static final long[] TIMES = new long[FRAMES];
    private static final List<View> VIEWS = new ArrayList<>();
    private static boolean loaded;
    private static boolean joined;
    private static int wait = 60;
    private static int view = -1;
    private static int frame = -1;
    private static boolean particles;
    private static long framesSinceReport;
    private static long cpuStart;
    private static int pair;
    private static int asked;

    private ClientBench() {
    }

    private record View(String name, boolean picture, Runnable setup) {
    }

    public static void install() {
        if ("config".equals(System.getenv("ANVIL_BENCH"))) {
            ConfigCheck.install();
            return;
        }
        if ("fly".equals(System.getenv("ANVIL_BENCH"))) {
            FlyBench.install();
            return;
        }
        if (System.getenv("ANVIL_SHADOWS") != null) {
            VIEWS.add(new View("shadows", true, ClientBench::shadows));
            listen();
            return;
        }
        VIEWS.add(new View("behind_wall", true, ClientBench::crowdBehindWall));
        VIEWS.add(new View("wall_with_holes", true, () -> {
            for (int x = -24; x <= 24; x += 4) {
                for (int y = -59; y <= -50; y += 3) {
                    server("setblock " + (1000 + x) + " " + y + " 1010 minecraft:air");
                }
            }
        }));
        VIEWS.add(new View("wall_from_the_side", true, () -> server("tp @a 962.5 -58 1004.5 -50 5")));
        VIEWS.add(new View("no_wall", true, () -> server("fill 965 -60 1010 1035 -40 1010 minecraft:air", "tp @a 1000.5 -56 1000.5 0 10")));
        VIEWS.add(new View("text", true, ClientBench::text));
        VIEWS.add(new View("edges", true, ClientBench::edges));
        VIEWS.add(new View("particles", false, () -> {
            server("fill 980 -60 970 1021 -48 974 minecraft:air", "kill @e[tag=edges]", "tick unfreeze", "tp @a 1000.5 -58 1000.5 180 0"); // Frozen ticks would freeze particles too.
            particles = true;
        }));
        VIEWS.add(new View("inventory", true, () -> {
            particles = false;
            Minecraft game = Minecraft.getInstance();
            game.particleEngine.clearParticles();
            game.gui.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        }));
        listen();
    }

    /** Models that reach out of their boxes, behind a wall just wide enough for the boxes: snouts, horse heads and text drawn through blocks must stay visible. */
    private static void edges() {
        server("tp @a 1000.0 -57 984.5 180 0", "fill 996 -60 973 1003 -57 973 minecraft:stone", "fill 994 -56 973 999 -52 973 minecraft:stone",
                "setblock 996 -59 972 minecraft:dragon_head[rotation=12]", "setblock 1003 -59 972 minecraft:dragon_head[rotation=4]",
                "summon minecraft:horse 998.7 -56 971.5 {NoAI:1b,NoGravity:1b,Silent:1b,PersistenceRequired:1b,Tags:[edges],Rotation:[-90f,0f]}",
                "summon minecraft:armor_stand 1002.0 -57.6 971.8 {Marker:1b,NoGravity:1b,Tags:[edges]}",
                "summon minecraft:text_display 1000.0 -58.5 971.8 {Tags:[edges],see_through:1b,width:1f,height:1f,text:\"Seen through\"}",
                "tick step 5"); // A text display shows nothing before its first tick.
    }

    /** With a shader pack: mobs behind short walls, the sun low at the side, so only their shadows can be seen. */
    private static void shadows() {
        server("time set 1500", "tp @a 1000.5 -56 1000.5 0 18", "fill 1001 -60 1008 1004 -56 1008 minecraft:stone", "fill 1007 -60 1008 1013 -56 1008 minecraft:stone",
                "summon minecraft:cow 1003.0 -60 1011.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}", "summon minecraft:cow 1010.8 -60 1011.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}",
                "fill 1003 -60 1014 1003 -58 1014 minecraft:chest");
    }

    private static void listen() {
        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        TickEvent.RenderTickEvent.Post.BUS.addListener((TickEvent.RenderTickEvent.Post event) -> frame(Minecraft.getInstance()));
    }

    private static void tick(Minecraft game) {
        if (!loaded && game.gui.overlay() == null) {
            loaded = true;
            System.out.println("BENCH loaded_ms=" + ManagementFactory.getRuntimeMXBean().getUptime());
            System.gc();
            System.out.println("BENCH client_heap_mb=" + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576);
            quads();
            particleCorners();
            DrawBench.models();
            DrawBench.formats();
            DrawBench.graphs();
            DrawBench.sorting();
            if (System.getenv("ANVIL_CHECK") != null) { // Repeats the slow way, so never in a timed run.
                StartupCheck.client();
            }
        }
        if (game.player == null || game.getSingleplayerServer() == null) {
            if (loaded && game.gui.screen() != null && ++asked % 40 == 0) {
                passWarning(game);
            }
            return;
        }
        if (!joined) {
            joined = true;
            if (!game.gui.hud.isHidden()) {
                game.gui.hud.toggle();
            } // Chat and the slowly fading vignette would differ between pictures.
            server("gamemode creative @a", "tick freeze", "time set noon", "weather clear", "gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false",
                    "forceload add 960 960 1040 1056", "fill 998 -60 998 1002 -59 1002 minecraft:stone", "tp @a 1000.5 -58 1000.5 0 0");
        }
        if (particles) {
            Random random = new Random();
            for (int i = 0; i < 500; i++) {
                game.particleEngine.createParticle(ParticleTypes.HAPPY_VILLAGER, 990 + random.nextInt(21), -58 + random.nextDouble() * 8, 980 + random.nextInt(14), 0, 0, 0);
            }
        }
        if (frame < 0 && --wait == 0) {
            if (view == 0 && game.level.getEntityCount() < (VIEWS.size() == 1 ? 3 : 384)) {
                wait = SETTLE_TICKS; // The mobs are not here yet on a busy PC.
            } else if (view >= 0) {
                frame = 0;
            } else {
                next(game);
            }
        }
    }

    /** The test world is a throwaway copy made without the other mods, and the game asks before opening such a world. */
    static void passWarning(Minecraft game) {
        var yes = java.util.Set.of("Proceed", "Yes", "I know what I'm doing!", "Load Anyway", "Continue");
        List<String> labels = new ArrayList<>();
        for (var child : List.copyOf(game.gui.screen().children())) {
            if (child instanceof net.minecraft.client.gui.components.Button button) {
                labels.add(button.getMessage().getString());
                if (yes.contains(button.getMessage().getString())) {
                    System.out.println("BENCH passed screen \"" + game.gui.screen().getTitle().getString() + "\" with \"" + button.getMessage().getString() + "\"");
                    button.onPress(new net.minecraft.client.input.MouseButtonEvent(0, 0, new net.minecraft.client.input.MouseButtonInfo(0, 0)));
                    return;
                }
            }
        }
        System.out.println("BENCH waiting at screen \"" + game.gui.screen().getTitle().getString() + "\" " + labels);
    }

    private static void next(Minecraft game) {
        if (++view == VIEWS.size()) {
            if (VIEWS.size() > 1) {
                DrawBench.terrain(game);
                DrawBench.covers(game);
            }
            System.out.println("BENCH DONE");
            game.stop();
            return;
        }
        VIEWS.get(view).setup.run();
        wait = SETTLE_TICKS;
    }

    /** Batching off and on in turn, frame by frame, so noise hits both the same. */
    private static boolean compare(Minecraft game, String name) {
        boolean vertices = name.equals("no_wall") || name.equals("text");
        if (!vertices && !name.equals("particles") && !name.equals("inventory") || pair == PAIRS * 2 + 2) {
            com.itmecasey.anvil.culling.DrawBatching.gui = true;
            com.itmecasey.anvil.culling.DrawBatching.particles = true;
            com.itmecasey.anvil.culling.DrawBatching.vertices = true;
            com.itmecasey.anvil.culling.DrawBatching.sorting = true;
            return false;
        }
        // The game stores a frame's time after this event, so this is the frame before the one now ending: it used the setting made two calls ago.
        if (pair > 1) {
            PAIR_TIMES[pair & 1][(pair - 2) / 2] = game.getFrameTimeNs();
        }
        com.itmecasey.anvil.culling.DrawBatching.gui = (pair & 1) == 1;
        com.itmecasey.anvil.culling.DrawBatching.particles = (pair & 1) == 1;
        com.itmecasey.anvil.culling.DrawBatching.vertices = !vertices || (pair & 1) == 1;
        com.itmecasey.anvil.culling.DrawBatching.sorting = !vertices || (pair & 1) == 1;
        if (++pair == PAIRS * 2 + 2) {
            Arrays.sort(PAIR_TIMES[0]);
            Arrays.sort(PAIR_TIMES[1]);
            System.out.printf("BENCH paired %s batching_off_ms=%.3f batching_on_ms=%.3f%n", name, PAIR_TIMES[0][PAIRS / 2] / 1e6, PAIR_TIMES[1][PAIRS / 2] / 1e6);
        }
        return true;
    }

    private static void frame(Minecraft game) {
        framesSinceReport++;
        if (frame < 0 || view >= VIEWS.size()) {
            return;
        }
        if (compare(game, VIEWS.get(view).name)) {
            return;
        }
        if (frame == 0) {
            cpuStart = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        }
        if (frame < FRAMES) {
            TIMES[frame++] = game.getFrameTimeNs();
            return;
        }
        double cpu = (ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - cpuStart) / 1e6 / FRAMES;
        long[] sorted = TIMES.clone();
        Arrays.sort(sorted);
        View current = VIEWS.get(view);
        System.out.printf("BENCH view=%s cpu_ms=%.3f frame_ms_p50=%.3f p95=%.3f particles=%s%s%n", current.name, cpu, sorted[FRAMES / 2] / 1e6, sorted[FRAMES * 95 / 100] / 1e6,
                game.particleEngine.countParticles(), occlusion() + " shaders=" + com.itmecasey.anvil.culling.Shaders.active());
        if (current.picture) {
            Path file = Path.of(System.getenv("ANVIL_BENCH_OUT"), current.name + ".png");
            Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> save(image, file));
        }
        frame = -1;
        pair = 0;
        next(game);
    }

    private static void save(NativeImage image, Path file) {
        try (image) {
            image.writeToFile(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void server(String... commands) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> Scene.run(server, commands));
    }

    /** 384 mobs, 300 chests and 200 skulls behind a stone wall. */
    private static void crowdBehindWall() {
        List<String> commands = new ArrayList<>(List.of("fill 965 -60 1010 1035 -40 1010 minecraft:stone"));
        String[] mobs = {"cow", "sheep", "pig", "zombie"};
        for (int i = 0; i < 384; i++) {
            commands.add("summon minecraft:" + mobs[i % 4] + " " + (976 + i % 32 * 1.5) + " -60 " + (1012.5 + i / 32 * 2) + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
        }
        commands.add("fill 985 -60 1038 1014 -51 1038 minecraft:chest[facing=north]");
        commands.add("fill 980 -60 1037 1019 -56 1037 minecraft:creeper_head");
        server(commands.toArray(new String[0]));
    }

    /** Name tags and signs, and how often the font texture changes inside one text. */
    private static void text() {
        if (Minecraft.getInstance().gui.hud.isHidden()) {
            Minecraft.getInstance().gui.hud.toggle();
        } // Hides name tags too.
        List<String> commands = new ArrayList<>(List.of("kill @e[type=!minecraft:player]", "fill 980 -60 1037 1019 -50 1038 minecraft:air"));
        for (int i = 0; i < 200; i++) {
            commands.add("summon minecraft:armor_stand " + (990 + i % 20) + " -60 " + (1008 + i / 20) + " {CustomName:\"Stand number " + i + "\",CustomNameVisible:1b,NoGravity:1b}");
            commands.add("setblock " + (990 + i % 20) + " " + (-60 + i / 20) + " 1020 minecraft:oak_sign[rotation=8]{front_text:{messages:[\"Line one\",\"Line " + i + "\",\"Line three\",\"four\"]}}");
        }
        server(commands.toArray(new String[0]));
        Font font = Minecraft.getInstance().font;
        int[] runs = new int[2];
        Object[] last = new Object[1];
        for (int i = 0; i < 200; i++) {
            font.prepareText("Stand number " + i, 0, 0, -1, false, 0x40000000).visit(new Font.GlyphVisitor() {
                @Override
                public void acceptGlyph(TextRenderable.Styled glyph) {
                    add(glyph);
                }

                @Override
                public void acceptEffect(TextRenderable effect) {
                    add(effect);
                }

                private void add(TextRenderable part) {
                    Object type = part.renderType(Font.DisplayMode.NORMAL);
                    runs[1]++;
                    if (type != last[0]) {
                        runs[0]++;
                        last[0] = type;
                    }
                }
            });
        }
        System.out.println("BENCH text glyphs=" + runs[1] + " draws=" + runs[0] + " for 200 name tags");
    }

    /** 20,000 random particles: same texture, color and light, and corners where turning each one with JOML puts them, within float rounding. */
    private static void particleCorners() {
        try {
            var type = net.minecraft.client.renderer.state.level.QuadParticleRenderState.class;
            var method = java.util.Arrays.stream(type.getDeclaredMethods()).filter(m -> m.getName().equals("renderRotatedQuad")).findFirst().orElseThrow();
            method.setAccessible(true);
            Object state = type.getConstructor().newInstance();
            var format = com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE;
            var expected = new com.mojang.blaze3d.vertex.BufferBuilder(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 20), com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, format);
            var actual = new com.mojang.blaze3d.vertex.BufferBuilder(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 20), com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, format);
            Random random = new Random(9);
            for (int i = 0; i < 20000; i++) {
                var turn = new org.joml.Quaternionf().rotationXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6);
                float x = random.nextFloat() * 64 - 32;
                float y = random.nextFloat() * 64 - 32;
                float z = random.nextFloat() * 64 - 32;
                float scale = random.nextFloat() * 2;
                float[] u = {random.nextFloat(), random.nextFloat()};
                float[] v = {random.nextFloat(), random.nextFloat()};
                int color = random.nextInt();
                int light = random.nextInt(16) << 4 | random.nextInt(16) << 20;
                method.invoke(state, actual, x, y, z, turn.x, turn.y, turn.z, turn.w, scale, u[0], u[1], v[0], v[1], color, light);
                for (int[] corner : new int[][] {{1, -1}, {1, 1}, {-1, 1}, {-1, -1}}) {
                    var at = new org.joml.Vector3f(corner[0], corner[1], 0).rotate(turn).mul(scale).add(x, y, z);
                    expected.addVertex(at.x, at.y, at.z).setUv(u[corner[0] > 0 ? 1 : 0], v[corner[1] > 0 ? 0 : 1]).setColor(color).setLight(light);
                }
            }
            var one = expected.buildOrThrow().vertexBuffer().order(java.nio.ByteOrder.nativeOrder());
            var two = actual.buildOrThrow().vertexBuffer().order(java.nio.ByteOrder.nativeOrder());
            float worst = 0;
            int wrong = one.remaining() == two.remaining() ? 0 : 1;
            for (int at = 0; wrong == 0 && at < one.remaining(); at += 4) {
                if (at % format.getVertexSize() < 12) {
                    worst = Math.max(worst, Math.abs(one.getFloat(at) - two.getFloat(at)));
                } else if (one.getInt(at) != two.getInt(at)) {
                    wrong++;
                }
            }
            System.out.println("SELFTEST " + (wrong == 0 && worst < 1e-4 ? "PASS" : "FAIL") + " particle corners (80000, " + wrong + " wrong, largest distance " + worst + " blocks)");
        } catch (ReflectiveOperationException e) {
            e.printStackTrace();
            System.out.println("SELFTEST FAIL particle corners threw " + e);
        }
    }

    private static String occlusion() {
        try {
            Class<?> type = Class.forName("com.itmecasey.anvil.culling.Occlusion");
            long frames = Math.max(1, framesSinceReport);
            framesSinceReport = 0;
            StringBuilder text = new StringBuilder();
            for (String field : new String[] {"hidden", "shown", "spentNs"}) {
                text.append(' ').append(field).append('=').append(type.getField(field).getLong(null) / frames);
                type.getField(field).setLong(null, 0);
            }
            return text + " per frame";
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    private static void quads() {
        System.out.println("BENCH quads baked=" + com.itmecasey.anvil.memory.Quads.QUADS + " shared=" + com.itmecasey.anvil.memory.Quads.SHARED_QUADS
                + " lists=" + com.itmecasey.anvil.memory.Quads.LISTS + " shared_lists=" + com.itmecasey.anvil.memory.Quads.SHARED_LISTS);
        try {
            String histogram = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                    new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", new Object[] {new String[0]}, new String[] {String[].class.getName()});
            java.nio.file.Files.writeString(Path.of(System.getenv("ANVIL_BENCH_OUT"), "histogram.txt"), histogram);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
