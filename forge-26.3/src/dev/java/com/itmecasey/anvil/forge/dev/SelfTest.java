package com.itmecasey.anvil.forge.dev;

import com.google.common.collect.Lists;
import com.itmecasey.anvil.ModInfo;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/** Headless self test: every changed method must answer exactly like the unchanged game. Prints SELFTEST lines and stops the server. */
public final class SelfTest {
    private static int failures;
    private static int tick = -1;
    private static MinecraftServer server;

    private SelfTest() {
    }

    public static void install() {
        ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            Scene.run(server, "forceload add -64 -64 127 127", "gamerule minecraft:spawn_mobs false");
            Scene.crowded(server);
            Scene.run(server, "fill -60 -60 60 -30 -56 90 minecraft:oak_stairs", "fill -58 -58 62 -40 -57 80 minecraft:air", "fill -50 -60 64 -40 -60 74 minecraft:oak_fence",
                    "setblock 0 -59 0 minecraft:shulker_box", "summon minecraft:shulker -38 -60 -40", "summon minecraft:minecart -30 -60 -40", "summon minecraft:happy_ghast -20 -58 -42",
                    "summon minecraft:ender_dragon -10 -40 -10 {NoAI:1b}");
            MobCheck.scene(server);
            tick = 0;
            server.tickRateManager().requestGameToSprint(100_000);
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener((TickEvent.ServerTickEvent.Post event) -> {
            if (tick >= 0 && ++tick == 200) {
                tick = -1;
                run();
            }
        });
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static void report(String name, String result) {
        check(name + " (" + result + ")", !result.startsWith("WRONG"));
    }

    private interface Check {
        void run() throws Exception;
    }

    private static void guarded(String name, Check check) {
        try {
            check.run();
        } catch (Throwable t) {
            t.printStackTrace();
            check(name + " threw " + t, false);
        }
    }

    private static void run() {
        failures = 0;
        ServerLevel level = server.overworld();
        check("server started with " + ModInfo.ID + " loaded", level != null);
        // With switches off most checks compare the game with itself and pass.
        guarded("switches", () -> check("every switch is on", com.itmecasey.anvil.config.ForgeConfig.VALUES.values().stream().allMatch(value -> value.get())));
        guarded("states", SelfTest::checkStates);
        guarded("shape caches", () -> check("shape caches equal the game's own", ShapeCheck.shapes()));
        guarded("entity collisions", () -> entityCollisions(level));
        guarded("block collisions", () -> blockCollisions(level));
        guarded("points of interest", () -> pointsOfInterest(level));
        guarded("scheduled ticks", SelfTest::scheduledTicks);
        guarded("hoppers", () -> hoppers(level));
        guarded("nearest target", () -> MobCheck.nearest(level, SelfTest::check));
        guarded("line of sight", () -> MobCheck.sight(level, SelfTest::check));
        guarded("brains", () -> MobCheck.minds(level, SelfTest::check));
        guarded("explosions", () -> MobCheck.explosions(level, SelfTest::check));
        guarded("light", () -> LightCheck.run(level, SelfTest::check));
        guarded("world generation", () -> GenCheck.run(level, SelfTest::check));
        guarded("path types", () -> MobCheck.paths(server, level, SelfTest::check));
        guarded("full blocks", () -> report("full blocks as shapes", MoveCheck.cubes(200_000)));
        guarded("wall check", () -> report("heads in blocks", MoveCheck.walls(level)));
        guarded("block effects", () -> report("ways through air", MoveCheck.air(level, level.getAllEntities().iterator().next(), 60_000)));
        guarded("wire power", () -> GapCheck.wires(level, SelfTest::check));
        guarded("things that lie still", () -> {
            if (com.itmecasey.anvil.logic.Resting.Counted.class.isAssignableFrom(net.minecraft.world.level.chunk.LevelChunkSection.class)) {
                GapCheck.resting(level, SelfTest::check);
            }
        });
        guarded("huge areas", () -> hugeAreas(level));
        guarded("missing classes", SelfTest::missingClasses);
        guarded("compression", SelfTest::compression);
        guarded("poi saving", () -> poiSaving(level));
        guarded("loaded chunks", () -> GapCheck.chunks(level, SelfTest::check));
        guarded("who is shown", () -> GapCheck.seen(server, level, SelfTest::check));
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }

    /** Every state, property and value: setValue must land on the state that differs in that one property only. */
    static void checkStates() {
        long checked = 0;
        long wrong = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                for (var property : state.getProperties()) {
                    for (Comparable<?> value : property.getPossibleValues()) {
                        var next = set(state, property, value);
                        checked++;
                        boolean ok = next.getBlock() == block && next.getValue(property).equals(value)
                                && state.getProperties().stream().allMatch(other -> other == property || next.getValue(other).equals(state.getValue(other)));
                        if (!ok) {
                            wrong++;
                        }
                    }
                }
            }
        }
        check("state transitions (" + checked + " checked, " + wrong + " wrong)", checked > 0 && wrong == 0);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, Comparable<?> value) {
        return state.setValue(property, (T) value);
    }

    private static List<AABB> boxes(ServerLevel level, int count) {
        Random random = new Random(7);
        List<AABB> boxes = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            boxes.add(entity.getBoundingBox());
            boxes.add(entity.getBoundingBox().expandTowards(random.nextDouble() - 0.5, -random.nextDouble(), random.nextDouble() - 0.5));
        }
        for (int i = 0; i < count; i++) {
            double x = random.nextDouble() * 180 - 62;
            double y = -66 + random.nextDouble() * 14;
            double z = random.nextDouble() * 180 - 62;
            boxes.add(new AABB(x, y, z, x + random.nextDouble() * 4, y + random.nextDouble() * 3, z + random.nextDouble() * 4));
        }
        return boxes;
    }

    private static void entityCollisions(ServerLevel level) {
        List<Entity> sources = new ArrayList<>();
        sources.add(null);
        level.getAllEntities().forEach(entity -> {
            if (sources.size() < 40 || !(entity instanceof net.minecraft.world.entity.animal.Animal)) {
                sources.add(entity);
            }
        });
        long checked = 0;
        long found = 0;
        long wrong = 0;
        for (AABB box : boxes(level, 400)) {
            Entity source = sources.get((int) (checked % sources.size()));
            AABB area = box.inflate(1.0E-7);
            List<Entity> all = new ArrayList<>();
            // Brute force over every entity, in no particular order.
            for (Entity entity : level.getAllEntities()) {
                if (entity != source && entity.getBoundingBox().intersects(area)) {
                    all.add(entity);
                }
            }
            for (var part : level.getPartEntities()) {
                if (part != source && part.getParent() != source && part.getBoundingBox().intersects(area)) {
                    all.add(part);
                }
            }
            var expected = all.stream().filter(source == null ? EntitySelector.CAN_BE_COLLIDED_WITH : EntitySelector.NO_SPECTATORS.and(source::canCollideWith))
                    .map(entity -> entity.getBoundingBox().toString()).sorted().toList();
            var actual = level.getEntityCollisions(source, box).stream().map(shape -> shape.bounds().toString()).sorted().toList();
            checked++;
            found += expected.size();
            if (!expected.equals(actual)) {
                wrong++;
            }
        }
        check("entity collisions (" + checked + " areas, " + found + " hits, " + wrong + " wrong)", found > 0 && wrong == 0);
    }

    /** A command can search the whole world; so many sections overflow a count. The game itself refuses areas far larger than its world. */
    private static void hugeAreas(ServerLevel level) {
        // Entities in chunks that are only partly loaded are left out, so a middling area, which the game's own code answers, is the measure.
        int all = level.getEntities((Entity) null, new AABB(-1.0E4, -1.0E4, -1.0E4, 1.0E4, 1.0E4, 1.0E4), entity -> true).size();
        boolean same = true;
        for (double reach : new double[] {1.0E5, 1.0E6, 1.0E7, 3.0E7}) {
            same &= level.getEntities((Entity) null, new AABB(-reach, -reach, -reach, reach, reach, reach), entity -> true).size() == all;
        }
        check("searches of the whole world (" + all + " entities)", all > 0 && same);
    }

    /** A mod's entity can have a method that names a class only the client has; asking such a class what it overrides must not load it. */
    private static void missingClasses() throws Exception {
        var writer = new org.objectweb.asm.ClassWriter(0);
        String name = "com/itmecasey/anvil/forge/dev/ClientOnlyCow";
        writer.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_ABSTRACT, name, null, "net/minecraft/world/entity/animal/cow/Cow", null);
        writer.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_ABSTRACT, "screen", "()Lmissing/ClientScreen;", null, null).visitEnd();
        writer.visitEnd();
        Class<?> cow = java.lang.invoke.MethodHandles.lookup().defineClass(writer.toByteArray());
        boolean trap = false;
        try {
            cow.getMethod("tick");
        } catch (NoClassDefFoundError e) {
            trap = true;
        }
        check("entity classes that name a missing class", trap && !com.itmecasey.anvil.logic.Solid.blocksOthers(cow) && com.itmecasey.anvil.logic.Solid.blocksOthers(net.minecraft.world.entity.monster.Shulker.class));
    }

    private static void blockCollisions(ServerLevel level) throws ReflectiveOperationException {
        Constructor<?> vanilla = Unmixed.load(BlockCollisions.class).getConstructor(CollisionGetter.class, Entity.class, AABB.class, boolean.class, BiFunction.class);
        Entity cow = level.getAllEntities().iterator().next();
        long checked = 0;
        long found = 0;
        long wrong = 0;
        for (AABB box : boxes(level, 6000)) {
            for (boolean suffocating : new boolean[] {false, true}) {
                BiFunction<BlockPos.MutableBlockPos, net.minecraft.world.phys.shapes.VoxelShape, String> describe = (pos, shape) -> pos + " " + shape.toAabbs();
                List<Object> expected = Lists.newArrayList((Iterator<?>) vanilla.newInstance(level, cow, box, suffocating, describe));
                List<Object> actual = Lists.newArrayList(new BlockCollisions<>(level, cow, box, suffocating, describe));
                checked++;
                found += expected.size();
                if (!expected.equals(actual)) {
                    wrong++;
                }
            }
        }
        check("block collisions (" + checked + " areas, " + found + " shapes, " + wrong + " wrong)", found > 0 && wrong == 0);
    }

    private static void pointsOfInterest(ServerLevel level) throws ReflectiveOperationException {
        PoiManager poi = level.getPoiManager();
        Method section = net.minecraft.world.level.chunk.storage.SectionStorage.class.getDeclaredMethod("getOrLoad", long.class);
        section.setAccessible(true);
        Random random = new Random(3);
        long found = 0;
        long wrong = 0;
        for (int i = 0; i < 300; i++) {
            BlockPos center = new BlockPos(random.nextInt(200) - 60, -60, random.nextInt(200) - 60);
            if (i % 10 == 0) { // Sections appear and points come and go between searches.
                Scene.run(server, "setblock " + center.getX() + " " + (-50 + i / 5) + " " + center.getZ() + " minecraft:barrel");
            }
            int radius = random.nextInt(64);
            var occupancy = PoiManager.Occupancy.values()[random.nextInt(3)];
            List<PoiRecord> expected = new ArrayList<>();
            ChunkPos middle = ChunkPos.containing(center);
            int reach = Math.floorDiv(radius, 16) + 1;
            for (int z = middle.z() - reach; z <= middle.z() + reach; z++) {
                for (int x = middle.x() - reach; x <= middle.x() + reach; x++) {
                    for (int y = level.getMinSectionY(); y <= level.getMaxSectionY(); y++) {
                        var stored = (java.util.Optional<?>) section.invoke(poi, SectionPos.asLong(x, y, z));
                        if (stored.isPresent()) {
                            ((net.minecraft.world.entity.ai.village.poi.PoiSection) stored.get()).getRecords(type -> true, occupancy)
                                    .filter(record -> Math.abs(record.getPos().getX() - center.getX()) <= radius && Math.abs(record.getPos().getZ() - center.getZ()) <= radius)
                                    .forEach(expected::add);
                        }
                    }
                }
            }
            found += expected.size();
            if (!expected.equals(poi.getInSquare(type -> true, center, radius, occupancy).toList())) {
                wrong++;
            }
        }
        check("points of interest (300 searches, " + found + " points, " + wrong + " wrong)", found > 0 && wrong == 0);
    }

    /** The same random schedule goes to an unchanged copy and to the live class; both must run the same ticks in the same order. */
    @SuppressWarnings("unchecked")
    private static void scheduledTicks() throws ReflectiveOperationException {
        Class<?> type = Unmixed.load(LevelTicks.class);
        LongPredicate loaded = chunk -> Math.floorMod(chunk, 7) != 3;
        Object vanilla = type.getConstructor(LongPredicate.class).newInstance(loaded);
        LevelTicks<Integer> live = new LevelTicks<>(loaded);
        Method add = type.getMethod("addContainer", ChunkPos.class, LevelChunkTicks.class);
        Method remove = type.getMethod("removeContainer", ChunkPos.class);
        Method schedule = type.getMethod("schedule", ScheduledTick.class);
        Method run = type.getMethod("tick", long.class, int.class, BiConsumer.class);
        for (int i = 0; i < 64; i++) {
            add.invoke(vanilla, new ChunkPos(i & 7, i >> 3), new LevelChunkTicks<Integer>());
            live.addContainer(new ChunkPos(i & 7, i >> 3), new LevelChunkTicks<>());
        }
        Random random = new Random(11);
        List<String> expected = new ArrayList<>();
        List<String> actual = new ArrayList<>();
        long order = 0;
        for (long now = 0; now < 6000; now++) {
            if (now % 90 < 40) { // Busy and quiet stretches.
                for (int i = random.nextInt(6); i > 0; i--) {
                    var next = new ScheduledTick<>(random.nextInt(4), new BlockPos(random.nextInt(128), random.nextInt(4), random.nextInt(128)), now + random.nextInt(120),
                            TickPriority.values()[random.nextInt(TickPriority.values().length)], order++);
                    schedule.invoke(vanilla, next);
                    live.schedule(next);
                }
            }
            if (now % 500 == 499) {
                ChunkPos pos = new ChunkPos(random.nextInt(8), random.nextInt(8));
                remove.invoke(vanilla, pos);
                live.removeContainer(pos);
                add.invoke(vanilla, pos, new LevelChunkTicks<Integer>());
                live.addContainer(pos, new LevelChunkTicks<>());
            }
            long time = now;
            int limit = now % 13 == 0 ? 2 : 65536;
            run.invoke(vanilla, now, limit, (BiConsumer<BlockPos, Integer>) (pos, what) -> expected.add(time + " " + pos + " " + what));
            live.tick(now, limit, (pos, what) -> actual.add(time + " " + pos + " " + what));
        }
        check("scheduled ticks (" + expected.size() + " in the same order)", expected.size() > 1000 && expected.equals(actual));
    }

    private static void tickHopper(ServerLevel level, BlockPos pos, int times) {
        for (int i = 0; i < times; i++) {
            if (level.getBlockEntity(pos) instanceof HopperBlockEntity hopper) {
                HopperBlockEntity.pushItemsTick(level, pos, level.getBlockState(pos), hopper);
            }
        }
    }

    private static int count(ServerLevel level, BlockPos pos) {
        int count = 0;
        var container = (net.minecraft.world.Container) level.getBlockEntity(pos);
        for (int i = 0; i < container.getContainerSize(); i++) {
            count += container.getItem(i).getCount();
        }
        return count;
    }

    /** Each change below happens while the hopper sleeps; the hopper has to notice it. */
    private static void hoppers(ServerLevel level) throws ReflectiveOperationException {
        BlockPos hopper = new BlockPos(47, 100, 47); // Its target is in the next chunk.
        BlockPos target = hopper.east();
        BlockPos source = hopper.above();
        String h = "47 100 47";
        String t = "48 100 47";
        String s = "47 101 47";
        // The world is kept between runs, and setting the same block again would keep the last run's items.
        Scene.run(server, "kill @e[type=item]", "setblock " + s + " minecraft:air", "setblock 46 101 47 minecraft:air", "setblock " + h + " minecraft:air", "setblock " + t + " minecraft:air");
        Scene.run(server, "setblock " + h + " minecraft:hopper[facing=east]", "setblock " + t + " minecraft:barrel");
        tickHopper(level, hopper, 40);
        Scene.run(server, "item replace block " + h + " container.0 with minecraft:stone 1");
        tickHopper(level, hopper, 10);
        check("hopper wakes for an item put into it", count(level, target) == 1);
        Scene.run(server, "summon minecraft:item 47.5 101.0 47.5 {Item:{id:\"minecraft:stone\",count:1},NoGravity:1b,Motion:[0.0d,0.0d,0.0d]}");
        tickHopper(level, hopper, 20);
        check("hopper wakes for a dropped item", count(level, target) == 2);
        tickHopper(level, hopper, 20);
        Scene.run(server, "setblock " + s + " minecraft:chest");
        tickHopper(level, hopper, 20);
        Scene.run(server, "item replace block " + s + " container.5 with minecraft:stone 1");
        tickHopper(level, hopper, 20);
        check("hopper wakes for an item in the chest above", count(level, target) == 3);
        Scene.run(server, "setblock 46 101 47 minecraft:chest[type=left,facing=north]", "setblock " + s + " minecraft:chest[type=right,facing=north]");
        tickHopper(level, hopper, 20);
        int before = count(level, target);
        Scene.run(server, "item replace block 46 101 47 container.0 with minecraft:stone 1");
        tickHopper(level, hopper, 20);
        check("hopper wakes for the other half of a double chest", count(level, target) == before + 1);
        for (int i = 0; i < 27; i++) {
            Scene.run(server, "item replace block " + t + " container." + i + " with minecraft:stone 64");
        }
        Scene.run(server, "item replace block " + h + " container.0 with minecraft:stone 3");
        tickHopper(level, hopper, 30);
        boolean waited = count(level, hopper) == 3;
        Scene.run(server, "item replace block " + t + " container.9 with minecraft:air");
        tickHopper(level, hopper, 30);
        check("hopper waits for a full target and wakes when a slot is free", waited && count(level, hopper) == 0);
        Scene.run(server, "fill 46 101 47 47 101 47 minecraft:air", "item replace block " + t + " container.9 with minecraft:air");
        tickHopper(level, hopper, 30);
        before = count(level, target);
        Scene.run(server, "summon minecraft:chest_minecart 47.5 101.0 47.5 {NoGravity:1b,Items:[{Slot:0b,id:\"minecraft:stone\",count:1}]}");
        tickHopper(level, hopper, 20);
        check("hopper wakes for a chest minecart", count(level, target) == before + 1);
        Scene.run(server, "kill @e[type=minecraft:chest_minecart]", "setblock " + t + " minecraft:air", "item replace block " + h + " container.0 with minecraft:stone 2");
        tickHopper(level, hopper, 30);
        Scene.run(server, "setblock " + t + " minecraft:barrel");
        tickHopper(level, hopper, 30);
        check("hopper wakes for a new container", count(level, target) == 2);
        // A furnace does not report its fuel and result slots.
        Scene.run(server, "setblock " + s + " minecraft:furnace", "setblock " + t + " minecraft:air", "setblock " + t + " minecraft:barrel");
        tickHopper(level, hopper, 30);
        Scene.run(server, "item replace block " + s + " container.2 with minecraft:stone 1");
        tickHopper(level, hopper, 30);
        check("hopper wakes for a furnace's result set by command", count(level, target) == 1);
        // A reload can turn the item it holds into fuel.
        Scene.run(server, "setblock " + s + " minecraft:air", "setblock " + t + " minecraft:furnace", "item replace block " + h + " container.0 with minecraft:stone 1");
        tickHopper(level, hopper, 30);
        boolean held = count(level, hopper) == 1;
        var resources = server.getServerResources().managers();
        var recipes = resources.getClass().getDeclaredField("recipes");
        recipes.setAccessible(true);
        Object old = recipes.get(resources);
        boolean[] burns = {true};
        net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent.BUS.addListener((net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent event) -> {
            if (burns[0] && event.getItemStack().is(net.minecraft.world.item.Items.STONE)) {
                event.setBurnTime(200);
            }
        });
        recipes.set(resources, new net.minecraft.world.item.crafting.RecipeManager(resources.fullRegistries().lookup()));
        tickHopper(level, hopper, 30);
        check("hopper wakes for new fuels after a reload", held && count(level, hopper) == 0);
        burns[0] = false;
        recipes.set(resources, old);
        Scene.run(server, "setblock " + t + " minecraft:air");
    }

    private static void compression() throws Exception {
        Random random = new Random(5);
        Class<?> vanillaEncoder = Unmixed.load(CompressionEncoder.class);
        Class<?> vanillaDecoder = Unmixed.load(CompressionDecoder.class);
        var live = new io.netty.channel.embedded.EmbeddedChannel(new CompressionEncoder(256));
        var vanilla = new io.netty.channel.embedded.EmbeddedChannel((io.netty.channel.ChannelHandler) vanillaEncoder.getConstructor(int.class).newInstance(256));
        var liveIn = new io.netty.channel.embedded.EmbeddedChannel(new CompressionDecoder(256, true));
        var vanillaIn = new io.netty.channel.embedded.EmbeddedChannel((io.netty.channel.ChannelHandler) vanillaDecoder.getConstructor(int.class, boolean.class).newInstance(256, true));
        int wrong = 0;
        for (int i = 0; i < 400; i++) {
            int size = i % 40 == 0 ? 1_000_000 + random.nextInt(1_000_000) : 1 + random.nextInt(i % 3 == 0 ? 300 : 40000);
            byte[] data = new byte[size];
            for (int at = 0; at < size; at++) {
                data[at] = (byte) (i % 2 == 0 ? random.nextInt() : at / 9);
            }
            var alloc = io.netty.buffer.PooledByteBufAllocator.DEFAULT;
            vanilla.writeOutbound(alloc.directBuffer().writeBytes(data));
            // Heap, direct and split buffers all occur on real connections.
            live.writeOutbound(i % 3 == 0 ? alloc.heapBuffer().writeBytes(data) : i % 3 == 1 ? alloc.directBuffer().writeBytes(data)
                    : alloc.compositeBuffer().addComponent(true, alloc.buffer().writeBytes(data, 0, size / 2)).addComponent(true, alloc.buffer().writeBytes(data, size / 2, size - size / 2)));
            io.netty.buffer.ByteBuf a = vanilla.readOutbound();
            io.netty.buffer.ByteBuf b = live.readOutbound();
            boolean ok = a.equals(b);
            liveIn.writeInbound(a.retain());
            vanillaIn.writeInbound(b.retain());
            io.netty.buffer.ByteBuf c = liveIn.readInbound();
            io.netty.buffer.ByteBuf d = vanillaIn.readInbound();
            ok &= c.equals(d) && c.readableBytes() == size && c.getByte(size - 1) == data[size - 1];
            if (!ok) {
                wrong++;
            }
            c.release();
            d.release();
            if (a.refCnt() != 1 || b.refCnt() != 1) {
                wrong++;
            }
            a.release();
            b.release();
        }
        check("compression (400 packets byte for byte, " + wrong + " wrong)", wrong == 0);
    }

    /** What is read back from disk must match what is in memory. */
    private static void poiSaving(ServerLevel level) throws Exception {
        ChunkPos pos = new ChunkPos(5, 5);
        PoiManager poi = level.getPoiManager();
        BlockPos extra = new BlockPos(85, -58, 85);
        Scene.run(server, "setblock 85 -58 85 minecraft:smoker");
        poi.flush(pos);
        var storageField = net.minecraft.world.level.chunk.storage.SectionStorage.class.getDeclaredField("simpleRegionStorage");
        storageField.setAccessible(true);
        var storage = (net.minecraft.world.level.chunk.storage.SimpleRegionStorage) storageField.get(poi);
        storage.synchronize(true).join();
        var saved = storage.read(pos).join().orElseThrow();
        long stored = saved.getCompoundOrEmpty("Sections").entrySet().stream()
                .mapToLong(entry -> ((net.minecraft.nbt.CompoundTag) entry.getValue()).getListOrEmpty("Records").size()).sum();
        long inMemory = poi.getInChunk(type -> true, pos, PoiManager.Occupancy.ANY).count();
        check("points of interest on disk (" + stored + " of " + inMemory + ")", inMemory > 0 && stored == inMemory
                && saved.getIntOr("DataVersion", 0) == net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version()
                && poi.getType(extra).isPresent());
    }
}
