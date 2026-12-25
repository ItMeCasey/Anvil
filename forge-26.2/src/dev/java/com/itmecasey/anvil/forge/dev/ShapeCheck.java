package com.itmecasey.anvil.forge.dev;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Apart from StartupCheck, because a server must not load client classes. */
final class ShapeCheck {
    private ShapeCheck() {
    }

    private static Object get(Object from, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }

    private static double ms(long since) {
        return Math.round((System.nanoTime() - since) / 1e4) / 100.0;
    }

    /** Every state's cached shape facts, against the ones the game's own constructor works out now. Works on a server too. */
    static boolean shapes() throws ReflectiveOperationException {
        Class<?> type = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache");
        Constructor<?> fresh = type.getDeclaredConstructor(BlockState.class);
        fresh.setAccessible(true);
        Field cache = BlockBehaviour.BlockStateBase.class.getDeclaredField("cache");
        cache.setAccessible(true);
        long states = 0;
        long wrong = 0;
        var distinct = new java.util.IdentityHashMap<Object, Object>();
        for (int round = 0; round < 3; round++) {
            long start = System.nanoTime();
            for (var block : BuiltInRegistries.BLOCK) {
                block.getStateDefinition().getPossibleStates().forEach(BlockState::initCache);
            }
            System.out.println("BENCH step shape_cache ms=" + ms(start));
        }
        for (var block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                Object actual = cache.get(state);
                states++;
                if ((actual == null) != block.hasDynamicShape()) {
                    wrong++;
                    continue;
                }
                if (actual == null) {
                    continue;
                }
                distinct.put(actual, actual);
                Object expected = fresh.newInstance(state);
                VoxelShape one = (VoxelShape) get(expected, type, "collisionShape");
                VoxelShape two = (VoxelShape) get(actual, type, "collisionShape");
                boolean ok = (one == two || one.toAabbs().equals(two.toAabbs()))
                        && Arrays.equals((boolean[]) get(expected, type, "faceSturdy"), (boolean[]) get(actual, type, "faceSturdy"))
                        && get(expected, type, "largeCollisionShape").equals(get(actual, type, "largeCollisionShape"))
                        && get(expected, type, "isCollisionShapeFullBlock").equals(get(actual, type, "isCollisionShapeFullBlock"));
                if (!ok) {
                    wrong++;
                }
            }
        }
        System.out.println("BENCH shape caches states=" + states + " objects=" + distinct.size());
        return states > 0 && wrong == 0;
    }
}
