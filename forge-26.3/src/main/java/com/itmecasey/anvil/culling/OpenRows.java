package com.itmecasey.anvil.culling;

import java.util.BitSet;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.Direction;

/** The blocks of a section that can be seen through, as 256 rows of 16 along x, and a flood fill that takes a whole row per step. */
public final class OpenRows {
    private final int[] open = new int[256];
    private final int[] waiting = new int[256];
    private final short[] queue = new short[256];
    private int first;
    private int count;

    public OpenRows(BitSet opaque) {
        long[] words = opaque.toLongArray();
        for (int row = 0; row < 256; row++) {
            int word = row >> 2;
            this.open[row] = word < words.length ? (int) (~words[word] >>> ((row & 3) << 4)) & 0xFFFF : 0xFFFF;
        }
    }

    public VisibilitySet resolve() {
        VisibilitySet result = new VisibilitySet();
        for (int row = 0; row < 256; row++) {
            int y = row >> 4;
            int z = row & 15;
            int edge = y == 0 || y == 15 || z == 0 || z == 15 ? 0xFFFF : 0x8001;
            int left;
            while ((left = this.open[row] & edge) != 0) {
                result.add(this.fill(row, Integer.lowestOneBit(left)));
            }
        }
        return result;
    }

    private Set<Direction> fill(int start, int seed) {
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        this.push(start, seed);
        while (this.count > 0) {
            int row = this.queue[this.first++ & 255];
            this.count--;
            int open = this.open[row];
            int bits = this.waiting[row] & open;
            this.waiting[row] = 0;
            if (bits == 0) {
                continue;
            }
            int before;
            do {
                before = bits;
                bits |= (bits << 1 | bits >>> 1) & open;
            } while (bits != before);
            this.open[row] = open & ~bits;
            if ((bits & 1) != 0) {
                sides.add(Direction.WEST);
            }
            if ((bits & 0x8000) != 0) {
                sides.add(Direction.EAST);
            }
            int y = row >> 4;
            int z = row & 15;
            if (y == 0) {
                sides.add(Direction.DOWN);
            } else {
                this.push(row - 16, bits);
            }
            if (y == 15) {
                sides.add(Direction.UP);
            } else {
                this.push(row + 16, bits);
            }
            if (z == 0) {
                sides.add(Direction.NORTH);
            } else {
                this.push(row - 1, bits);
            }
            if (z == 15) {
                sides.add(Direction.SOUTH);
            } else {
                this.push(row + 1, bits);
            }
        }
        return sides;
    }

    /** A row waits at most once, so 256 places are enough. */
    private void push(int row, int bits) {
        bits &= this.open[row];
        if (bits != 0) {
            if (this.waiting[row] == 0) {
                this.queue[this.first + this.count++ & 255] = (short) row;
            }
            this.waiting[row] |= bits;
        }
    }
}
