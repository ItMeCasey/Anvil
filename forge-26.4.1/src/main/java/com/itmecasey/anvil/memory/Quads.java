package com.itmecasey.anvil.memory;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.Direction;

/** Shares equal quads and equal quad lists between models while they are baked. The tables are dropped when baking ends. */
public final class Quads {
    public static final LongAdder QUADS = new LongAdder();
    public static final LongAdder SHARED_QUADS = new LongAdder();
    public static final LongAdder LISTS = new LongAdder();
    public static final LongAdder SHARED_LISTS = new LongAdder();
    private static final Direction[] SIDES = Direction.values();
    private static volatile Tables tables;

    private Quads() {
    }

    private record Tables(ConcurrentHashMap<BakedQuad, BakedQuad> quads, ConcurrentHashMap<Key, QuadCollection> lists) {
    }

    public static void bakingStarted() {
        tables = new Tables(new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
    }

    public static void bakingFinished() {
        tables = null;
    }

    public static BakedQuad share(BakedQuad quad) {
        Tables current = tables;
        if (current == null || quad == null) {
            return quad;
        }
        QUADS.increment();
        BakedQuad shared = current.quads.putIfAbsent(quad, quad);
        if (shared == null) {
            return quad;
        }
        SHARED_QUADS.increment();
        return shared;
    }

    public static QuadCollection share(QuadCollection list) {
        Tables current = tables;
        if (current == null || list == QuadCollection.EMPTY) {
            return list;
        }
        LISTS.increment();
        QuadCollection shared = current.lists.putIfAbsent(new Key(list), list);
        if (shared == null) {
            return list;
        }
        SHARED_LISTS.increment();
        return shared;
    }

    /** The quads are shared already, so comparing references is enough. */
    private static final class Key {
        private final Object[] quads;
        private final int[] sizes = new int[SIDES.length + 1];
        private final int hash;

        Key(QuadCollection list) {
            List<BakedQuad> all = list.getAll();
            this.quads = all.toArray();
            this.sizes[SIDES.length] = list.getQuads(null).size();
            for (int i = 0; i < SIDES.length; i++) {
                this.sizes[i] = list.getQuads(SIDES[i]).size();
            }
            int h = Arrays.hashCode(this.sizes);
            for (Object quad : this.quads) {
                h = h * 31 + System.identityHashCode(quad);
            }
            this.hash = h;
        }

        @Override
        public int hashCode() {
            return this.hash;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key key) || key.hash != this.hash || key.quads.length != this.quads.length || !Arrays.equals(key.sizes, this.sizes)) {
                return false;
            }
            for (int i = 0; i < this.quads.length; i++) {
                if (this.quads[i] != key.quads[i]) {
                    return false;
                }
            }
            return true;
        }
    }
}
