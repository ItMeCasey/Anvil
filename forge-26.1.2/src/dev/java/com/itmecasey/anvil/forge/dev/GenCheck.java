package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.worldgen.BiomeColumns;
import com.mojang.datafixers.util.Pair;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.level.material.Fluids;

/** The parts of world generation that can be asked directly, next to unchanged copies. bench/gen.sh compares whole chunks. */
final class GenCheck {
    private interface Ask {
        Object at(int i) throws ReflectiveOperationException;
    }

    private GenCheck() {
    }

    static void run(ServerLevel level, BiConsumer<String, Boolean> check) throws ReflectiveOperationException {
        Random random = new Random(9);
        int count = 200_000;
        double[] spots = new double[count * 3];
        for (int i = 0; i < spots.length; i++) {
            // Near, far, past the point where coordinates wrap, and exactly on the grid.
            double size = i / 3 % 4 == 0 ? 50 : i / 3 % 4 == 1 ? 30_000 : 6.0E7;
            spots[i] = i / 3 % 4 == 3 ? random.nextInt(4000) - 2000 : (random.nextDouble() - 0.5) * size;
        }

        Class<?> perlinType = Unmixed.load(PerlinNoise.class, ImprovedNoise.class, SimplexNoise.class);
        Method create = perlinType.getMethod("create", RandomSource.class, int.class, double.class, double[].class);
        double[] more = {0, 1, 0.5, 0, 2};
        PerlinNoise perlin = PerlinNoise.create(RandomSource.create(4), -7, 1.5, more);
        Object perlinCopy = create.invoke(null, RandomSource.create(4), -7, 1.5, more);
        Method value = perlinType.getMethod("getValue", double.class, double.class, double.class, double.class, double.class);
        Method live = PerlinNoise.class.getMethod("getValue", double.class, double.class, double.class, double.class, double.class);
        compare("perlin noise", count, check, i -> value.invoke(perlinCopy, spots[i * 3], spots[i * 3 + 1], spots[i * 3 + 2], i % 5 == 0 ? 8.5 : 0.0, spots[i * 3 + 1]),
                i -> live.invoke(perlin, spots[i * 3], spots[i * 3 + 1], spots[i * 3 + 2], i % 5 == 0 ? 8.5 : 0.0, spots[i * 3 + 1]));

        Class<?> islandsType = Unmixed.load(DensityFunctions.class, SimplexNoise.class).getClassLoader().loadClass(DensityFunctions.class.getName() + "$EndIslandDensityFunction");
        var constructor = islandsType.getDeclaredConstructor(long.class);
        constructor.setAccessible(true);
        DensityFunction islandsCopy = (DensityFunction) constructor.newInstance(0L);
        DensityFunction islands = DensityFunctions.endIslands(0L);
        // A walk over neighbors, as chunks do it, then places all over the world.
        DensityFunction.SinglePointContext[] places = new DensityFunction.SinglePointContext[24_000];
        for (int i = 0; i < places.length; i++) {
            boolean walk = i < 20_000;
            places[i] = new DensityFunction.SinglePointContext(walk ? 2000 + i % 200 * 8 : random.nextInt(60_000_000) - 30_000_000, 0, walk ? -900 + i / 200 * 8 : random.nextInt(60_000_000) - 30_000_000);
        }
        compare("end islands", places.length, check, i -> islandsCopy.compute(places[i]), i -> islands.compute(places[i]));

        List<Holder.Reference<Biome>> biomes = level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().toList();
        BiomeManager manager = new BiomeManager((x, y, z) -> biomes.get(Math.floorMod(x * 31 + y * 17 + z * 7, biomes.size())), 12345L);
        if ((Object) manager instanceof BiomeColumns.Access) {
            BiomeColumns columns = new BiomeColumns(manager);
            BlockPos[] blocks = new BlockPos[count];
            for (int i = 0; i < count; i++) {
                blocks[i] = i % 50 == 0 ? new BlockPos(random.nextInt(8000) - 4000, random.nextInt(500) - 100, random.nextInt(8000) - 4000) : new BlockPos(-40 + i / 4096, 200 - i % 256, 25 + i / 256 % 16);
            }
            compare("biomes down columns", count, check, i -> manager.getBiome(blocks[i]), i -> columns.at(blocks[i].getX(), blocks[i].getY(), blocks[i].getZ()));
        }

        Class<?> climate = Unmixed.load(Climate.class);
        float[][] points = new float[1500][13];
        for (float[] point : points) {
            for (int i = 0; i < 12; i += 2) {
                float a = random.nextFloat() * 2 - 1;
                float b = random.nextFloat() * 2 - 1;
                point[i] = Math.min(a, b);
                point[i + 1] = Math.max(a, b);
            }
            point[12] = random.nextInt(4) == 0 ? random.nextFloat() : 0;
        }
        float[][] targets = new float[count][6];
        for (float[] target : targets) {
            for (int i = 0; i < 6; i++) {
                target[i] = random.nextFloat() * 2.4F - 1.2F;
            }
        }
        compare("biome search", count, check, search(climate, points, targets), search(Climate.class, points, targets));

        boolean fluids = BuiltInRegistries.FLUID.stream().flatMap(fluid -> fluid.getStateDefinition().getPossibleStates().stream())
                .allMatch(state -> state.isEmpty() == (state.getType() == Fluids.EMPTY) && state.isEmpty() == state.isEmpty());
        check.accept("empty fluids", fluids);
    }

    private static Ask search(Class<?> climate, float[][] points, float[][] targets) throws ReflectiveOperationException {
        ClassLoader loader = climate.getClassLoader();
        Class<?> parameter = loader.loadClass(climate.getName() + "$Parameter");
        Class<?> point = loader.loadClass(climate.getName() + "$ParameterPoint");
        Method span = parameter.getMethod("span", float.class, float.class);
        Method make = climate.getMethod("parameters", parameter, parameter, parameter, parameter, parameter, parameter, float.class);
        List<Pair<Object, Integer>> values = new ArrayList<>();
        for (int i = 0; i < points.length; i++) {
            float[] p = points[i];
            Object[] args = new Object[7];
            for (int j = 0; j < 6; j++) {
                args[j] = span.invoke(null, p[j * 2], p[j * 2 + 1]);
            }
            args[6] = p[12];
            values.add(Pair.of(make.invoke(null, args), i));
        }
        Class<?> listType = loader.loadClass(climate.getName() + "$ParameterList");
        Object list = listType.getConstructor(List.class).newInstance(values);
        Method target = climate.getMethod("target", float.class, float.class, float.class, float.class, float.class, float.class);
        Object[] asked = new Object[targets.length];
        for (int i = 0; i < asked.length; i++) {
            float[] t = targets[i];
            asked[i] = target.invoke(null, t[0], t[1], t[2], t[3], t[4], t[5]);
        }
        Method find = listType.getMethod("findValue", loader.loadClass(climate.getName() + "$TargetPoint"));
        return i -> find.invoke(list, asked[i]);
    }

    private static void compare(String name, int count, BiConsumer<String, Boolean> check, Ask old, Ask live) throws ReflectiveOperationException {
        int wrong = 0;
        for (int i = 0; i < count; i++) {
            // Boxed doubles are equal only when every bit is.
            if (!old.at(i).equals(live.at(i))) {
                wrong++;
            }
        }
        long[] times = new long[2];
        for (int round = 0; round < 6; round++) {
            for (int side = 0; side < 2; side++) {
                Ask ask = side == 0 ? old : live;
                long start = System.nanoTime();
                for (int i = 0; i < count; i++) {
                    ask.at(i);
                }
                times[side] = Math.min(times[side] == 0 ? Long.MAX_VALUE : times[side], System.nanoTime() - start);
            }
        }
        System.out.printf("BENCH paired %s old_ns=%.1f new_ns=%.1f%n", name.replace(' ', '_'), (double) times[0] / count, (double) times[1] / count);
        check.accept(name + " (" + count + ", " + wrong + " wrong)", wrong == 0);
    }
}
