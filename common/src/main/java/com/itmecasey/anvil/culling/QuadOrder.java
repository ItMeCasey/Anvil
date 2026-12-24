package com.itmecasey.anvil.culling;

import java.util.Arrays;

/** The far ones first, equal ones in their old order: the game's merge sort asks a comparator for every step, this sorts plain numbers. */
public final class QuadOrder {
    private QuadOrder() {
    }

    public static int[] farToNear(float[] distances) {
        int count = distances.length;
        long[] keys = new long[count];
        for (int i = 0; i < count; i++) {
            int bits = Float.floatToIntBits(distances[i]);
            // As a whole number this is ordered like Float.compare, turned around.
            keys[i] = (long) ~(bits ^ bits >> 31 & 0x7FFFFFFF) << 32 | i;
        }
        Arrays.sort(keys);
        int[] order = new int[count];
        for (int i = 0; i < count; i++) {
            order[i] = (int) keys[i];
        }
        return order;
    }
}
