package com.itmecasey.anvil.worldgen;

/** A node of the game's biome search tree. */
public interface BiomeNode {
    /** The distance to the target, or any number that is not below the limit when the distance is not. */
    long anvil$distance(long[] target, long limit);
}
