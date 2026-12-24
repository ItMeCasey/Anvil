package com.itmecasey.anvil.worldgen;

import java.util.concurrent.atomic.AtomicLongArray;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * Which chunks of the End hold the middle of an island. Every column looks at the 625 chunks around it, and neighbors look at almost the same ones.
 * A slot holds the chunk and its answer in one number, so threads can share it without locks.
 */
public final class IslandMemory {
    private static final int LIMIT = 1 << 27;
    private final AtomicLongArray slots = new AtomicLongArray(1 << 14);

    public interface Holder {
        IslandMemory anvil$islands();
    }

    public boolean island(SimplexNoise noise, double x, double z) {
        if (Math.abs(x) >= LIMIT || Math.abs(z) >= LIMIT) {
            return noise.getValue(x, z) < -0.9F;
        }
        int chunkX = (int) x;
        int chunkZ = (int) z;
        // 28 bits each, then "in use" and the answer.
        long key = (chunkX & 0xFFFFFFFL) << 30 | (chunkZ & 0xFFFFFFFL) << 2 | 2;
        int slot = (chunkX & 127) << 7 | chunkZ & 127;
        long stored = this.slots.getOpaque(slot);
        if ((stored & ~1L) == key) {
            return (stored & 1) != 0;
        }
        boolean island = noise.getValue(x, z) < -0.9F;
        this.slots.setOpaque(slot, island ? key | 1 : key);
        return island;
    }
}
