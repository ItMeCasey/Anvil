package com.itmecasey.anvil.culling;

import java.util.Arrays;
import net.minecraft.core.BlockPos;

/** Light and shade of the blocks in and around the section being built. Every slot knows its block, so a clash only costs a second look. */
public final class LightMemory {
    private static final int SIZE = 8192;
    /** Outside every world: a block is at most 30 million away. */
    private static final long NONE = BlockPos.asLong(-33554432, 0, 0);

    public final long[] lightKeys = new long[SIZE];
    public final int[] light = new int[SIZE];
    public final long[] shadeKeys = new long[SIZE];
    public final float[] shade = new float[SIZE];

    public LightMemory() {
        this.clear();
    }

    /** 16 by 16 by 32 blocks have their own slot. */
    public static int slot(long key) {
        return BlockPos.getX(key) & 15 | (BlockPos.getZ(key) & 15) << 4 | (BlockPos.getY(key) & 31) << 8;
    }

    public void clear() {
        Arrays.fill(this.lightKeys, NONE);
        Arrays.fill(this.shadeKeys, NONE);
    }
}
