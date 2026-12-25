package com.itmecasey.anvil.startup;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What the game works out about a block state's shapes depends on the shapes alone, so states with the same shape objects share one result. */
public final class BlockShapes {
    /** Blocks that build a new shape for every state never match; the limit keeps their shapes from piling up. */
    private static final int LIMIT = 4096;
    private static final ConcurrentMap<Key, Object> RESULTS = new ConcurrentHashMap<>();

    private BlockShapes() {
    }

    /** Shapes are compared as objects, not by content. */
    public record Key(VoxelShape collision, VoxelShape support, VoxelShape current) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.collision == this.collision && key.support == this.support && key.current == this.current;
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(this.collision) * 31 + System.identityHashCode(this.support)) * 31 + System.identityHashCode(this.current);
        }
    }

    public static Object get(Key key) {
        return RESULTS.get(key);
    }

    public static void put(Key key, Object result) {
        if (RESULTS.size() >= LIMIT) {
            RESULTS.clear();
        }
        RESULTS.put(key, result);
    }
}
