package com.itmecasey.anvil.worldgen;

import java.util.Arrays;
import net.minecraft.core.Holder;
import net.minecraft.util.LinearCongruentialGenerator;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;

/** BiomeManager.getBiome for one thread that walks down columns: keeps the eight random offsets around the last block and the last biomes read. */
public final class BiomeColumns {
    private final BiomeResolver source;
    private final long seed;
    /** Two layers of four corners with three offsets each; a layer's place is its y modulo two. */
    private final double[] offsets = new double[24];
    private final int[] layerY = new int[2];
    private final boolean[] layerSet = new boolean[2];
    private int cornerX = Integer.MIN_VALUE;
    private int cornerZ = Integer.MIN_VALUE;
    private final long[] keys = new long[2048];
    @SuppressWarnings("unchecked")
    private final Holder<Biome>[] biomes = new Holder[2048];

    public interface Access {
        BiomeResolver anvil$source();

        long anvil$seed();
    }

    public BiomeColumns(BiomeManager manager) {
        this.source = ((Access) manager).anvil$source();
        this.seed = ((Access) manager).anvil$seed();
    }

    public Holder<Biome> at(int blockX, int blockY, int blockZ) {
        int x = blockX - 2;
        int y = blockY - 2;
        int z = blockZ - 2;
        int parentX = x >> 2;
        int parentY = y >> 2;
        int parentZ = z >> 2;
        if (parentX != this.cornerX || parentZ != this.cornerZ) {
            this.cornerX = parentX;
            this.cornerZ = parentZ;
            Arrays.fill(this.layerSet, false);
        }
        int low = layer(parentY);
        int high = layer(parentY + 1);
        double fractX = (x & 3) / 4.0;
        double fractY = (y & 3) / 4.0;
        double fractZ = (z & 3) / 4.0;
        int nearest = 0;
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            int at = ((i & 2) == 0 ? low : high) + ((i & 4) >> 1 | i & 1) * 3;
            double distance = Mth.square(((i & 1) == 0 ? fractZ : fractZ - 1.0) + this.offsets[at + 2])
                    + Mth.square(((i & 2) == 0 ? fractY : fractY - 1.0) + this.offsets[at + 1])
                    + Mth.square(((i & 4) == 0 ? fractX : fractX - 1.0) + this.offsets[at]);
            if (least > distance) {
                nearest = i;
                least = distance;
            }
        }
        return biome(parentX + (nearest >> 2), parentY + (nearest >> 1 & 1), parentZ + (nearest & 1));
    }

    private int layer(int y) {
        int layer = y & 1;
        int start = layer * 12;
        if (!this.layerSet[layer] || this.layerY[layer] != y) {
            this.layerSet[layer] = true;
            this.layerY[layer] = y;
            for (int i = 0; i < 4; i++) {
                int x = this.cornerX + (i >> 1);
                int z = this.cornerZ + (i & 1);
                long value = LinearCongruentialGenerator.next(this.seed, x);
                value = LinearCongruentialGenerator.next(value, y);
                value = LinearCongruentialGenerator.next(value, z);
                value = LinearCongruentialGenerator.next(value, x);
                value = LinearCongruentialGenerator.next(value, y);
                value = LinearCongruentialGenerator.next(value, z);
                this.offsets[start + i * 3] = offset(value);
                value = LinearCongruentialGenerator.next(value, this.seed);
                this.offsets[start + i * 3 + 1] = offset(value);
                value = LinearCongruentialGenerator.next(value, this.seed);
                this.offsets[start + i * 3 + 2] = offset(value);
            }
        }
        return start;
    }

    private static double offset(long value) {
        return (Math.floorMod(value >> 24, 1024) / 1024.0 - 0.5) * 0.9;
    }

    private Holder<Biome> biome(int x, int y, int z) {
        long key = (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
        int slot = (x & 3) << 9 | (z & 3) << 7 | y & 127;
        Holder<Biome> biome = this.biomes[slot];
        if (biome == null || this.keys[slot] != key) {
            biome = this.source.getNoiseBiome(x, y, z);
            this.keys[slot] = key;
            this.biomes[slot] = biome;
        }
        return biome;
    }
}
