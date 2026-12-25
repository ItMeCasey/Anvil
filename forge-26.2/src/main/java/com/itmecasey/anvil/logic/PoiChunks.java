package com.itmecasey.anvil.logic;

/** Remembers which sections of a chunk hold points of interest; told when that changes. */
public interface PoiChunks {
    void anvil$forget(long chunkKey);
}
