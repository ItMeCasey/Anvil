package com.itmecasey.anvil.forge.dev;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CubePointRange;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.OffsetDoubleList;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Moving through and against blocks. */
final class MoveCheck {
    private MoveCheck() {
    }

    /** A full block as the game builds it, against the one it gets now: every question a collision, a look or a join can ask. */
    static String cubes(int count) throws ReflectiveOperationException {
        var constructor = ArrayVoxelShape.class.getDeclaredConstructor(DiscreteVoxelShape.class, DoubleList.class, DoubleList.class, DoubleList.class);
        constructor.setAccessible(true);
        DiscreteVoxelShape cells = new BitSetDiscreteVoxelShape(1, 1, 1);
        cells.fill(0, 0, 0);
        DoubleList points = new CubePointRange(1);
        double[] near = {0, 1.0E-7, -1.0E-7, 5.0E-8, 1.0E-6, -1.0E-6, 1, 1 + 1.0E-7, 1 - 1.0E-7, 0.5};
        Random random = new Random(21);
        int wrong = 0;
        int touching = 0;
        for (int i = 0; i < count; i++) {
            int reach = i % 3 == 0 ? 20_000_000 : 300;
            double[] at = {random.nextInt(reach * 2) - reach, random.nextInt(400) - 64, random.nextInt(reach * 2) - reach};
            VoxelShape one = (VoxelShape) constructor.newInstance(cells, new OffsetDoubleList(points, at[0]), new OffsetDoubleList(points, at[1]), new OffsetDoubleList(points, at[2]));
            VoxelShape two = Shapes.block().move(at[0], at[1], at[2]);
            double[] low = new double[3];
            double[] high = new double[3];
            for (int a = 0; a < 3; a++) {
                double size = random.nextInt(3) == 0 ? 1 : random.nextDouble() * 2;
                double edge = random.nextBoolean() ? near[random.nextInt(near.length)] : random.nextDouble() * 4 - 2;
                low[a] = random.nextBoolean() ? at[a] + edge : at[a] + edge - size;
                high[a] = low[a] + size;
            }
            AABB box = new AABB(low[0], low[1], low[2], high[0], high[1], high[2]);
            Vec3 from = box.getCenter();
            Vec3 to = new Vec3(at[0] + random.nextDouble() * 2 - 0.5, at[1] + random.nextDouble() * 2 - 0.5, at[2] + random.nextDouble() * 2 - 0.5);
            BlockPos origin = i % 2 == 0 ? BlockPos.ZERO : BlockPos.containing(from);
            boolean same = one.bounds().equals(two.bounds()) && one.toAabbs().equals(two.toAabbs()) && one.isEmpty() == two.isEmpty()
                    && Shapes.joinIsNotEmpty(one, Shapes.create(box), BooleanOp.AND) == Shapes.joinIsNotEmpty(two, Shapes.create(box), BooleanOp.AND)
                    && Shapes.joinIsNotEmpty(one, Shapes.create(box), BooleanOp.ONLY_FIRST) == Shapes.joinIsNotEmpty(two, Shapes.create(box), BooleanOp.ONLY_FIRST)
                    && one.closestPointTo(from).equals(two.closestPointTo(from))
                    && String.valueOf(look(one, from, to, origin)).equals(String.valueOf(look(two, from, to, origin)));
            for (Direction.Axis axis : Direction.Axis.values()) {
                double way = random.nextInt(4) == 0 ? near[random.nextInt(near.length)] - 0.5 : random.nextDouble() * 6 - 3;
                double moved = one.collide(axis, box, way);
                touching += moved != way ? 1 : 0;
                same &= Double.doubleToLongBits(moved) == Double.doubleToLongBits(two.collide(axis, box, way)) && one.getCoords(axis).equals(two.getCoords(axis))
                        && one.min(axis) == two.min(axis) && one.max(axis) == two.max(axis)
                        && one.min(axis, from.y, from.z) == two.min(axis, from.y, from.z) && one.max(axis, from.y, from.z) == two.max(axis, from.y, from.z);
            }
            for (Direction side : Direction.values()) {
                same &= one.getFaceShape(side).toAabbs().equals(two.getFaceShape(side).toAabbs());
            }
            if (!same) {
                wrong++;
            }
        }
        return (wrong == 0 && touching > count / 20 ? "" : "WRONG ") + count + " full blocks, " + touching + " stopped a move, " + wrong + " wrong";
    }

    private static Object look(VoxelShape shape, Vec3 from, Vec3 to, BlockPos origin) {
        var hit = shape.clip(from, to, origin);
        return hit == null ? null : hit.getLocation() + " " + hit.getDirection() + " " + hit.isInside();
    }

    /** Wherever the shortcut says "only air", the game's own walk must not meet another block. */
    static String air(ServerLevel level, Entity mob, int count) throws ReflectiveOperationException {
        var shortcut = java.util.Arrays.stream(Entity.class.getDeclaredMethods()).filter(m -> m.getName().endsWith("onlyAir") && m.getReturnType() == boolean.class).findFirst().orElseThrow();
        shortcut.setAccessible(true);
        Random random = new Random(33);
        int skipped = 0;
        int[] wrong = new int[1];
        int[] met = new int[1];
        for (int i = 0; i < count; i++) {
            double x = random.nextInt(260) - 60 + (random.nextInt(3) == 0 ? random.nextInt(2) * 0.4 + 0.3 : random.nextDouble());
            double y = -61 + random.nextInt(8) + (random.nextBoolean() ? 0 : random.nextDouble());
            double z = random.nextInt(200) - 60 + random.nextDouble();
            double width = 0.1 + random.nextDouble() * (i % 10 == 0 ? 3 : 0.8);
            Vec3 way = i % 3 == 0 ? Vec3.ZERO : new Vec3(random.nextGaussian(), random.nextGaussian() * 0.5, random.nextGaussian()).scale(random.nextInt(5) == 0 ? 2 : 0.2);
            AABB from = new AABB(x, y, z, x + width, y + 0.2 + random.nextDouble() * 2, z + width);
            AABB to = from.move(way);
            if (!(boolean) shortcut.invoke(mob, from, to)) {
                continue;
            }
            skipped++;
            AABB target = to.deflate(1.0E-5F);
            BlockGetter.forEachBlockIntersectedBetween(from.getBottomCenter(), to.getBottomCenter(), target, (pos, step) -> {
                met[0]++;
                if (!level.getBlockState(pos).isAir()) {
                    wrong[0]++;
                }
                return true;
            });
            // The game also walks one axis after the other.
            for (Direction.Axis[] order : List.of(new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z}, new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z, Direction.Axis.X})) {
                AABB here = from;
                for (Direction.Axis axis : order) {
                    AABB next = here.move(Vec3.ZERO.with(axis, way.get(axis)));
                    BlockGetter.forEachBlockIntersectedBetween(here.getBottomCenter(), next.getBottomCenter(), next.deflate(1.0E-5F), (pos, step) -> {
                        if (!level.getBlockState(pos).isAir()) {
                            wrong[0]++;
                        }
                        return true;
                    });
                    here = next;
                }
            }
        }
        return (wrong[0] == 0 && skipped > count / 10 ? "" : "WRONG ") + count + " ways, " + skipped + " through air only, " + met[0] + " blocks met there, " + wrong[0] + " not air";
    }

    /** Heads of every size in and around all kinds of blocks, against the game's own way of asking. */
    static String walls(ServerLevel level) {
        Random random = new Random(8);
        BlockPos corner = new BlockPos(0, 120, 0);
        BlockState[] kinds = Stream.of(Blocks.STONE, Blocks.SOUL_SAND, Blocks.MUD, Blocks.STONE_SLAB, Blocks.OAK_STAIRS, Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.PISTON, Blocks.HONEY_BLOCK, Blocks.POWDER_SNOW, Blocks.COBWEB)
                .map(block -> block.defaultBlockState()).toArray(BlockState[]::new);
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(11, 11, 11))) {
            level.setBlock(pos, random.nextInt(3) == 0 ? kinds[random.nextInt(kinds.length)] : Blocks.AIR.defaultBlockState(), 18);
        }
        int wrong = 0;
        int inside = 0;
        int count = 0;
        for (var type : List.of(EntityTypes.COW, EntityTypes.ZOMBIE, EntityTypes.GHAST, EntityTypes.CHICKEN, EntityTypes.SILVERFISH, EntityTypes.IRON_GOLEM, EntityTypes.BAT)) {
            Entity mob = type.create(level, EntitySpawnReason.COMMAND);
            for (int i = 0; i < 20_000; i++, count++) {
                double y = random.nextInt(12) + (random.nextBoolean() ? 0 : random.nextDouble());
                mob.setPos(corner.getX() + random.nextDouble() * 12, corner.getY() + y - (random.nextBoolean() ? mob.getEyeHeight() : 0), corner.getZ() + random.nextDouble() * 12);
                float width = mob.getBbWidth() * 0.8F;
                AABB eyes = AABB.ofSize(mob.getEyePosition(), width, 1.0E-6, width);
                boolean expected = BlockPos.betweenClosedStream(eyes).anyMatch(pos -> {
                    BlockState state = level.getBlockState(pos);
                    return !state.isAir() && state.isSuffocating(level, pos)
                            && Shapes.joinIsNotEmpty(state.getCollisionShape(level, pos).move(pos), Shapes.create(eyes), BooleanOp.AND);
                });
                inside += expected ? 1 : 0;
                wrong += expected == mob.isInWall() ? 0 : 1;
            }
            mob.discard();
        }
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(11, 11, 11))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
        }
        return (wrong == 0 && inside > count / 50 ? "" : "WRONG ") + count + " heads, " + inside + " in a block, " + wrong + " wrong";
    }

    private static void repeat(String name, int times, Runnable work) {
        Micro.time(name, times, () -> {
            for (int i = 0; i < times; i++) {
                work.run();
            }
        });
    }

    static void bench(ServerLevel level) {
        List<Entity> mobs = new ArrayList<>();
        level.getAllEntities().forEach(entity -> {
            if (entity instanceof LivingEntity) {
                mobs.add(entity);
            }
        });
        var chunk = level.getChunk(0, 0);
        repeat("chunk.packet", 40, () -> Micro.keep(new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null)));
        repeat("chunk.copy_for_saving", 40, () -> Micro.keep(net.minecraft.world.level.chunk.storage.SerializableChunkData.copyOf(level, chunk)));
        var copy = net.minecraft.world.level.chunk.storage.SerializableChunkData.copyOf(level, chunk);
        repeat("chunk.write", 40, () -> Micro.keep(copy.write()));
        Vec3 walk = new Vec3(0.12, -0.0784, 0.07);
        Micro.time("logic.cube_shapes.walk", mobs.size(), () -> {
            for (Entity mob : mobs) {
                Micro.keep(Entity.collideBoundingBox(mob, walk, mob.getBoundingBox(), level, List.of()));
            }
        });
        Micro.time("logic.wall_check", mobs.size(), () -> {
            for (Entity mob : mobs) {
                Micro.keep(mob.isInWall());
            }
        });
        Micro.time("logic.block_effects.stand", mobs.size(), () -> {
            for (Entity mob : mobs) {
                mob.applyEffectsFromBlocks(mob.position(), mob.position());
            }
        });
        Micro.time("logic.block_effects.walk", mobs.size(), () -> {
            for (Entity mob : mobs) {
                mob.applyEffectsFromBlocks(mob.position().subtract(0.12, 0, 0.07), mob.position());
            }
        });
    }
}
