package com.itmecasey.anvil.culling;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * The biomes last asked for by one thread. Blending the color of one block asks for the 25 columns around it, and its neighbor for 20 of the same again.
 * A stamp stands for one level between two changes of its chunks, so an old answer is never used.
 */
public final class BiomeCache {
    private static final AtomicInteger STAMPS = new AtomicInteger();
    private static final ThreadLocal<BiomeCache> CACHES = ThreadLocal.withInitial(BiomeCache::new);

    /** 32 by 16 by 8 blocks: a section and the edge around it, in the order meshes are built. */
    private final long[] places = new long[4096];
    private final int[] stamps = new int[4096];
    @SuppressWarnings("unchecked")
    private final Holder<Biome>[] biomes = new Holder[4096];

    /** Implemented by the client level. */
    public interface Stamped {
        int anvil$stamp();
    }

    public static int newStamp() {
        return STAMPS.incrementAndGet();
    }

    public static Holder<Biome> get(int stamp, BlockPos pos, Function<BlockPos, Holder<Biome>> game) {
        BiomeCache cache = CACHES.get();
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int slot = (z & 7) << 9 | (y & 15) << 5 | x & 31;
        long place = pos.asLong();
        if (cache.stamps[slot] == stamp && cache.places[slot] == place) {
            return cache.biomes[slot];
        }
        Holder<Biome> biome = game.apply(pos);
        cache.places[slot] = place;
        cache.biomes[slot] = biome;
        cache.stamps[slot] = stamp;
        return biome;
    }
}
