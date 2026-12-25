package com.itmecasey.anvil.forge.dev;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Mob AI, path finding and explosions against the game's own code. */
final class MobCheck {
    interface Report extends BiConsumer<String, Boolean> {
    }

    private MobCheck() {
    }

    /** A small place with every kind of block that a path, a line of sight or a blast treats differently. */
    static void scene(MinecraftServer server) {
        String[] blocks = {"stone", "water", "lava", "fire", "oak_fence", "cactus", "sweet_berry_bush", "wither_rose", "powder_snow", "honey_block", "oak_door[half=lower]", "rail",
                "cobweb", "scaffolding", "obsidian", "glass", "oak_slab", "oak_stairs[waterlogged=true]", "campfire", "magma_block", "oak_trapdoor", "nether_portal", "oak_leaves",
                "iron_bars", "pointed_dripstone", "lily_pad", "tnt", "soul_sand", "chest", "white_carpet"};
        Random random = new Random(21);
        Scene.run(server, "fill 60 -60 -60 92 -52 -28 minecraft:air", "fill 60 -61 -60 92 -61 -28 minecraft:stone");
        for (int i = 0; i < 900; i++) {
            // strict: no neighbor updates, so nothing falls, burns or pops off while it is built
            Scene.run(server, "setblock " + (60 + random.nextInt(33)) + " " + (-60 + (int) (Math.pow(random.nextDouble(), 2) * 7)) + " " + (-60 + random.nextInt(33)) + " minecraft:"
                    + blocks[random.nextInt(blocks.length)] + " strict");
        }
    }

    private static Vec3 spot(Random random) {
        return new Vec3(60 + random.nextDouble() * 33, -61 + random.nextDouble() * 9, -60 + random.nextDouble() * 33);
    }

    static void explosions(ServerLevel level, Report report) throws ReflectiveOperationException {
        Class<?> type = Unmixed.load(ServerExplosion.class);
        var constructor = type.getConstructors()[0];
        Method vanillaRays = type.getDeclaredMethod("calculateExplodedPositions");
        vanillaRays.setAccessible(true);
        Method liveRays = ServerExplosion.class.getDeclaredMethod("calculateExplodedPositions");
        liveRays.setAccessible(true);
        List<Entity> sources = new ArrayList<>();
        sources.add(null);
        for (EntityType<?> kind : List.of(EntityTypes.TNT, EntityTypes.CREEPER, EntityTypes.WITHER_SKULL, EntityTypes.TNT_MINECART, EntityTypes.END_CRYSTAL)) {
            sources.add(kind.create(level, EntitySpawnReason.COMMAND));
        }
        // PrimedTnt's own rules spare portals.
        var field = PrimedTnt.class.getDeclaredField("USED_PORTAL_DAMAGE_CALCULATOR");
        field.setAccessible(true);
        ExplosionDamageCalculator[] rules = {null, new ExplosionDamageCalculator(), (ExplosionDamageCalculator) field.get(null)};
        Random random = new Random(5);
        report.accept("explosion rules of the game are recognized", sources.stream().allMatch(source -> com.itmecasey.anvil.logic.Blast.plainRules(new net.minecraft.world.level.SimpleExplosionDamageCalculator(true, true, java.util.Optional.empty(), java.util.Optional.empty()), source)
                && (source == null || com.itmecasey.anvil.logic.Blast.plainRules(new net.minecraft.world.level.EntityBasedExplosionDamageCalculator(source), source))));
        int wrong = 0;
        long blocks = 0;
        for (int i = 0; i < 300; i++) {
            Entity source = sources.get(i % sources.size());
            Vec3 center = i % 50 == 0 ? new Vec3(70, -64 + random.nextDouble(), -40) : spot(random);
            float radius = i % 40 == 0 ? 12.0F : 0.5F + random.nextFloat() * 6;
            Object[] args = {level, source, null, rules[i % rules.length], center, radius, false, Explosion.BlockInteraction.KEEP};
            level.getRandom().setSeed(i);
            List<?> expected = (List<?>) vanillaRays.invoke(constructor.newInstance(args));
            long next = level.getRandom().nextLong();
            level.getRandom().setSeed(i);
            List<?> actual = (List<?>) liveRays.invoke(ServerExplosion.class.getConstructors()[0].newInstance(args));
            blocks += expected.size();
            if (!expected.equals(actual) || next != level.getRandom().nextLong()) {
                wrong++;
            }
        }
        report.accept("explosion blocks (300 explosions, " + blocks + " blocks in the same order, " + wrong + " wrong)", blocks > 0 && wrong == 0);

        Method vanillaSeen = type.getMethod("getSeenPercent", Vec3.class, Entity.class);
        List<Entity> targets = new ArrayList<>();
        for (EntityType<?> kind : List.of(EntityTypes.TNT, EntityTypes.COW, EntityTypes.ITEM, EntityTypes.GHAST, EntityTypes.VILLAGER)) {
            targets.add(kind.create(level, EntitySpawnReason.COMMAND));
        }
        wrong = 0;
        int partly = 0;
        for (int i = 0; i < 4000; i++) {
            Entity target = targets.get(i % targets.size());
            target.setPos(spot(random));
            Vec3 center = spot(random);
            float expected = (float) vanillaSeen.invoke(null, center, target);
            partly += expected > 0 && expected < 1 ? 1 : 0;
            if (expected != ServerExplosion.getSeenPercent(center, target)) {
                wrong++;
            }
        }
        report.accept("explosion exposure (4000 entities, " + partly + " partly covered, " + wrong + " wrong)", partly > 0 && wrong == 0);

        // Whole explosions: many TNT, most of them in the same few places, must be pushed exactly as before.
        List<PrimedTnt> crowd = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            PrimedTnt tnt = new PrimedTnt(level, 0, 0, 0, null);
            tnt.setPos(i % 4 == 0 ? spot(random) : new Vec3(70 + i % 3, -58, -45));
            level.addFreshEntity(tnt);
            crowd.add(tnt);
        }
        wrong = 0;
        int pushed = 0;
        for (int i = 0; i < 40; i++) {
            Vec3 center = i % 2 == 0 ? new Vec3(71 + random.nextDouble() * 3, -58, -46 + random.nextDouble() * 3) : spot(random);
            Object[] args = {level, null, null, null, center, 4.0F, false, Explosion.BlockInteraction.KEEP};
            crowd.forEach(tnt -> tnt.setDeltaMovement(Vec3.ZERO));
            type.getMethod("explode").invoke(constructor.newInstance(args));
            List<Vec3> expected = crowd.stream().map(Entity::getDeltaMovement).toList();
            crowd.forEach(tnt -> tnt.setDeltaMovement(Vec3.ZERO));
            ((ServerExplosion) ServerExplosion.class.getConstructors()[0].newInstance(args)).explode();
            pushed += (int) expected.stream().filter(push -> push.lengthSqr() > 0).count();
            if (!expected.equals(crowd.stream().map(Entity::getDeltaMovement).toList())) {
                wrong++;
            }
        }
        crowd.forEach(Entity::discard);
        report.accept("explosion push (40 explosions, " + pushed + " pushes, " + wrong + " wrong)", pushed > 0 && wrong == 0);
    }

    static void sight(ServerLevel level, Report report) {
        Random random = new Random(9);
        List<LivingEntity> mobs = new ArrayList<>();
        for (EntityType<?> kind : List.of(EntityTypes.ZOMBIE, EntityTypes.VILLAGER, EntityTypes.SPIDER, EntityTypes.GHAST, EntityTypes.RABBIT)) {
            mobs.add((LivingEntity) kind.create(level, EntitySpawnReason.COMMAND));
        }
        int wrong = 0;
        int seen = 0;
        for (int i = 0; i < 20000; i++) {
            LivingEntity viewer = mobs.get(i % 5);
            LivingEntity target = mobs.get((i + 1 + i / 5 % 4) % 5);
            viewer.setPos(spot(random));
            target.setPos(i % 500 == 0 ? viewer.position().add(127 + random.nextDouble() * 2, 0, 0) : i % 501 == 0 ? viewer.position() : spot(random));
            Vec3 from = new Vec3(viewer.getX(), viewer.getEyeY(), viewer.getZ());
            Vec3 to = new Vec3(target.getX(), target.getEyeY(), target.getZ());
            boolean expected = to.distanceTo(from) <= 128
                    && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS;
            seen += expected ? 1 : 0;
            if (expected != viewer.hasLineOfSight(target)) {
                wrong++;
            }
        }
        report.accept("line of sight (20000 looks, " + seen + " clear, " + wrong + " wrong)", seen > 100 && seen < 19900 && wrong == 0);
    }

    static void nearest(ServerLevel level, Report report) {
        Random random = new Random(13);
        List<LivingEntity> all = new ArrayList<>();
        level.getAllEntities().forEach(entity -> {
            if (entity instanceof LivingEntity living) {
                all.add(living);
            }
        });
        int wrong = 0;
        int found = 0;
        for (int i = 0; i < 400; i++) {
            LivingEntity source = i % 7 == 0 ? null : all.get(random.nextInt(all.size()));
            TargetingConditions conditions = (i % 2 == 0 ? TargetingConditions.forNonCombat() : TargetingConditions.forCombat()).range(random.nextDouble() * 60);
            if (i % 3 == 0) {
                conditions.selector((entity, where) -> (entity.getId() & 3) != 0);
            }
            if (source instanceof Mob mob) {
                mob.getSensing().tick();
            }
            Vec3 center = source == null ? all.get(random.nextInt(all.size())).position() : source.position();
            double best = -1.0;
            LivingEntity expected = null;
            for (LivingEntity entity : all) {
                if (conditions.test(level, source, entity)) {
                    double distance = entity.distanceToSqr(center.x, center.y, center.z);
                    if (best == -1.0 || distance < best) {
                        best = distance;
                        expected = entity;
                    }
                }
            }
            found += expected != null ? 1 : 0;
            if (expected != level.getNearestEntity(all, conditions, source, center.x, center.y, center.z)) {
                wrong++;
            }
        }
        report.accept("nearest target (400 searches, " + found + " found, " + wrong + " wrong)", found > 0 && wrong == 0);
        wrong = 0;
        for (LivingEntity center : all) {
            List<LivingEntity> expected = new ArrayList<>(all);
            expected.sort(Comparator.comparingDouble(center::distanceToSqr));
            List<LivingEntity> actual = new ArrayList<>(all);
            com.itmecasey.anvil.logic.Distances.sort(actual, center);
            wrong += expected.equals(actual) ? 0 : 1;
        }
        report.accept("entities by distance (" + all.size() + " lists, " + wrong + " wrong)", wrong == 0);
    }

    static void paths(MinecraftServer server, ServerLevel level, Report report) throws ReflectiveOperationException {
        Class<?> type = Unmixed.load(WalkNodeEvaluator.class);
        Method vanilla = type.getMethod("getPathTypeStatic", PathfindingContext.class, BlockPos.MutableBlockPos.class);
        Method vanillaAround = type.getMethod("checkNeighbourBlocks", PathfindingContext.class, int.class, int.class, int.class, PathType.class);
        Mob mob = (Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        mob.setPos(75, -60, -45);
        int asked = 0;
        int states = 0;
        BlockPos free = new BlockPos(75, 200, -45);
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            level.getChunkAt(free).getSection(level.getSectionIndex(200)).setBlockState(free.getX() & 15, free.getY() & 15, free.getZ() & 15, block.defaultBlockState());
            states++;
            asked += com.itmecasey.anvil.logic.PathEffects.of(level, free, PathType.OPEN) == com.itmecasey.anvil.logic.PathEffects.ASK ? 1 : 0;
        }
        level.getChunkAt(free).getSection(level.getSectionIndex(200)).setBlockState(free.getX() & 15, free.getY() & 15, free.getZ() & 15, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        // Fire set without telling players: the game's own path type may be old, but it asks each neighbor for its danger every time.
        BlockPos beside = new BlockPos(75, 150, -45);
        PathfindingContext walk = new PathfindingContext(level, mob);
        PathType before = WalkNodeEvaluator.checkNeighbourBlocks(walk, 74, 150, -45, PathType.OPEN);
        level.setBlock(beside, net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH.defaultBlockState(), 16);
        PathType after = WalkNodeEvaluator.checkNeighbourBlocks(walk, 74, 150, -45, PathType.OPEN);
        Object live = vanillaAround.invoke(null, walk, 74, 150, -45, PathType.OPEN);
        level.setBlock(beside, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
        report.accept("danger set without telling players", before == PathType.OPEN && after == live && after != before);
        report.accept("path effects are remembered (" + asked + " of " + states + " blocks are asked every time)", asked == 0);
        Random random = new Random(17);
        int wrong = 0;
        int checked = 0;
        Set<PathType> kinds = EnumSet.noneOf(PathType.class);
        for (int round = 0; round < 6; round++) {
            // The second one is a region that ends in the middle of the place; what is outside it counts as air.
            var region = new net.minecraft.world.level.PathNavigationRegion(level, new BlockPos(round % 2 == 0 ? 40 : 72, -64, -80), new BlockPos(110, -40, round % 3 == 0 ? -50 : 0));
            for (net.minecraft.world.level.CollisionGetter where : List.of(level, region)) {
                PathfindingContext context = new PathfindingContext(where, mob);
                // Outside a region the shared cache would keep the air for the next one, in the game as well, so those places are left out here.
                for (int i = 0; i < 6000; i++) {
                    BlockPos pos = BlockPos.containing(spot(random));
                    if (where == region && (pos.getX() < 82 || pos.getX() > 90 || pos.getZ() > -52)) {
                        continue;
                    }
                    Object expected = vanilla.invoke(null, context, pos.mutable());
                    Object actual = WalkNodeEvaluator.getPathTypeStatic(context, pos.mutable());
                    Object around = vanillaAround.invoke(null, context, pos.getX(), pos.getY(), pos.getZ(), PathType.OPEN);
                    kinds.add((PathType) expected);
                    checked++;
                    if (expected != actual || around != WalkNodeEvaluator.checkNeighbourBlocks(context, pos.getX(), pos.getY(), pos.getZ(), PathType.OPEN)) {
                        wrong++;
                    }
                }
            }
            for (int i = 0; i < 40; i++) { // What is remembered has to notice changed blocks.
                BlockPos pos = BlockPos.containing(spot(random));
                String block = List.of("air", "stone", "lava", "water", "cactus").get(random.nextInt(5));
                Scene.run(server, "setblock " + pos.getX() + " " + Math.max(-60, pos.getY()) + " " + pos.getZ() + " minecraft:" + block);
            }
        }
        report.accept("path types (" + checked + " places, " + kinds.size() + " kinds, " + wrong + " wrong)", kinds.size() > 10 && wrong == 0);
    }

    private static final class Recorder implements BehaviorControl<LivingEntity> {
        final String name;
        final Random random;
        final List<String> log;
        final Runnable extra;
        boolean running;

        Recorder(String name, long seed, List<String> log, Runnable extra) {
            this.name = name;
            this.random = new Random(seed);
            this.log = log;
            this.extra = extra;
        }

        @Override
        public Behavior.Status getStatus() {
            return this.running ? Behavior.Status.RUNNING : Behavior.Status.STOPPED;
        }

        @Override
        public Set<MemoryModuleType<?>> getRequiredMemories() {
            return Set.of(MemoryModuleType.LOOK_TARGET);
        }

        @Override
        public boolean tryStart(ServerLevel level, LivingEntity body, long time) {
            this.running = this.random.nextInt(4) == 0;
            this.log.add("try " + this.name + this.running);
            if (this.random.nextInt(20) == 0) {
                this.extra.run();
            }
            return this.running;
        }

        @Override
        public void tickOrStop(ServerLevel level, LivingEntity body, long time) {
            this.running = this.random.nextInt(3) != 0;
            this.log.add("tick " + this.name + this.running);
        }

        @Override
        public void doStop(ServerLevel level, LivingEntity body, long time) {
            this.running = false;
            this.log.add("stop " + this.name);
        }

        @Override
        public String debugString() {
            return this.name;
        }
    }

    /** The same script of behaviors, activities and expiring memories, run by a given copy of the brain class. */
    private static List<String> brainLog(Class<?> type, ServerLevel level, LivingEntity body) throws ReflectiveOperationException {
        List<String> log = new ArrayList<>();
        Object[] brain = new Object[1];
        Method tick = type.getMethod("tick", ServerLevel.class, LivingEntity.class);
        Method switchTo = type.getMethod("setActiveActivityIfPossible", Activity.class);
        Method add = type.getMethod("addActivity", Activity.class, ImmutableList.class, Set.class, Set.class);
        Method remember = type.getMethod("setMemoryWithExpiry", MemoryModuleType.class, Object.class, long.class);
        Method has = type.getMethod("hasMemoryValue", MemoryModuleType.class);
        List<Activity> activities = List.of(Activity.CORE, Activity.IDLE, Activity.WORK, Activity.PANIC, Activity.FIGHT, Activity.REST);
        Random random = new Random(3);
        brain[0] = type.getConstructor().newInstance();
        for (int step = 0; step < 3000; step++) {
            if (step % 500 == 0) {
                List<Pair<Integer, BehaviorControl<LivingEntity>>> behaviors = new ArrayList<>();
                Activity activity = activities.get(step / 500);
                for (int i = 0; i < 9; i++) {
                    Activity other = activities.get(random.nextInt(activities.size()));
                    behaviors.add(Pair.of(random.nextInt(5), new Recorder(step + "/" + i, random.nextLong(), log, () -> {
                        try {
                            switchTo.invoke(brain[0], other); // The active activity changes while behaviors are being started.
                        } catch (ReflectiveOperationException e) {
                            throw new IllegalStateException(e);
                        }
                    })));
                }
                add.invoke(brain[0], activity, ImmutableList.copyOf(behaviors), ImmutableSet.of(), ImmutableSet.of());
            }
            if (random.nextInt(9) == 0) {
                remember.invoke(brain[0], MemoryModuleType.LOOK_TARGET, new net.minecraft.world.entity.ai.behavior.BlockPosTracker(BlockPos.ZERO), (long) random.nextInt(6));
            }
            tick.invoke(brain[0], level, body);
            log.add("memory " + has.invoke(brain[0], MemoryModuleType.LOOK_TARGET));
        }
        type.getMethod("stopAll", ServerLevel.class, LivingEntity.class).invoke(brain[0], level, body);
        return log;
    }

    static void minds(ServerLevel level, Report report) throws ReflectiveOperationException {
        LivingEntity body = (LivingEntity) EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        List<String> expected = brainLog(Unmixed.load(Brain.class), level, body);
        report.accept("brains (" + expected.size() + " steps in the same order)", expected.size() > 10000 && expected.equals(brainLog(Brain.class, level, body)));
    }

    private static Runnable idleBrain(Class<?> type, ServerLevel level, LivingEntity body) throws ReflectiveOperationException {
        Object brain = type.getConstructor().newInstance();
        List<Activity> activities = List.of(Activity.CORE, Activity.IDLE, Activity.WORK, Activity.PANIC, Activity.REST, Activity.PLAY);
        for (Activity activity : activities) {
            List<Pair<Integer, BehaviorControl<LivingEntity>>> behaviors = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                behaviors.add(Pair.of(i, new Idle()));
            }
            type.getMethod("addActivity", Activity.class, ImmutableList.class, Set.class, Set.class).invoke(brain, activity, ImmutableList.copyOf(behaviors), ImmutableSet.of(), ImmutableSet.of());
        }
        type.getMethod("useDefaultActivity").invoke(brain);
        Method tick = type.getMethod("tick", ServerLevel.class, LivingEntity.class);
        return () -> {
            try {
                for (int i = 0; i < 200; i++) {
                    tick.invoke(brain, level, body);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
    }

    private static final class Idle implements BehaviorControl<LivingEntity> {
        @Override
        public Behavior.Status getStatus() {
            return Behavior.Status.STOPPED;
        }

        @Override
        public Set<MemoryModuleType<?>> getRequiredMemories() {
            return Set.of();
        }

        @Override
        public boolean tryStart(ServerLevel level, LivingEntity body, long time) {
            return false;
        }

        @Override
        public void tickOrStop(ServerLevel level, LivingEntity body, long time) {
        }

        @Override
        public void doStop(ServerLevel level, LivingEntity body, long time) {
        }

        @Override
        public String debugString() {
            return "idle";
        }
    }

    /** Times for the switches of this file, on the finished benchmark scene. */
    static void bench(MinecraftServer server, ServerLevel level) {
        scene(server);
        List<Mob> mobs = new ArrayList<>();
        List<net.minecraft.world.entity.npc.villager.Villager> villagers = new ArrayList<>();
        level.getAllEntities().forEach(entity -> {
            if (entity instanceof Mob mob) {
                mobs.add(mob);
            }
            if (entity instanceof net.minecraft.world.entity.npc.villager.Villager villager) {
                villagers.add(villager);
            }
        });
        Mob walker = (Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        walker.setPos(64.5, -60, -56.5);
        walker.setOnGround(true);
        Mob wide = (Mob) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        wide.setPos(64.5, -60, -56.5);
        wide.setOnGround(true);
        Random random = new Random(2);
        List<BlockPos> goals = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            goals.add(new BlockPos(62 + random.nextInt(29), -60, -58 + random.nextInt(29)));
        }
        Micro.time("logic.path_types.zombie", goals.size(), () -> goals.forEach(goal -> Micro.keep(walker.getNavigation().createPath(goal, 1))));
        Micro.time("logic.path_types.golem", goals.size(), () -> goals.forEach(goal -> Micro.keep(wide.getNavigation().createPath(goal, 1))));
        Micro.time("logic.brain", villagers.size(), () -> villagers.forEach(villager -> villager.getBrain().tick(level, villager)));
        try {
            // In turn, so both are warm: the walk over 60 behaviors that have nothing to do, about what a villager has.
            Runnable vanilla = idleBrain(Unmixed.load(Brain.class), level, villagers.get(0));
            Runnable live = idleBrain(Brain.class, level, villagers.get(0));
            for (int i = 0; i < 3; i++) {
                Micro.time("paired logic.brain vanilla", 200, vanilla);
                Micro.time("paired logic.brain live", 200, live);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        Micro.time("logic.line_of_sight", mobs.size(), () -> {
            for (int i = 0; i < mobs.size(); i++) {
                Micro.keep(mobs.get(i).hasLineOfSight(mobs.get((i + 37) % mobs.size())));
            }
        });
        TargetingConditions conditions = TargetingConditions.forNonCombat().range(32);
        List<LivingEntity> living = List.copyOf(mobs);
        Micro.time("logic.nearest_target.search", 20, () -> {
            for (int i = 0; i < 20; i++) {
                Mob mob = mobs.get(i * 17);
                mob.getSensing().tick();
                Micro.keep(level.getNearestEntity(living, conditions, mob, mob.getX(), mob.getEyeY(), mob.getZ()));
            }
        });
        var sensor = new net.minecraft.world.entity.ai.sensing.NearestLivingEntitySensor<LivingEntity>() {
            void look(LivingEntity body) {
                this.doTick(level, body);
            }
        };
        Micro.time("logic.nearest_target.sensor", 20, () -> villagers.subList(0, 20).forEach(sensor::look));
        Micro.time("logic.explosions.blocks", 1, () -> explode(level, new Vec3(76, -58, -44), 4));
        Micro.time("logic.explosions.large", 1, () -> explode(level, new Vec3(76, -58, -44), 8));
        List<PrimedTnt> crowd = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            PrimedTnt tnt = new PrimedTnt(level, 72.5 + i % 3 * 0.25, -57, -44.5, null);
            level.addFreshEntity(tnt);
            crowd.add(tnt);
        }
        Micro.time("logic.explosions.with_300_tnt", 1, () -> explode(level, new Vec3(76, -57, -44), 4));
        crowd.forEach(Entity::discard);
    }

    private static void explode(ServerLevel level, Vec3 center, float radius) {
        level.getRandom().setSeed(1);
        Micro.keep(new ServerExplosion(level, null, null, null, center, radius, false, Explosion.BlockInteraction.KEEP).explode());
    }
}
