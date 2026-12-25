package com.itmecasey.anvil.worldgen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** A chunk a region has found, and what to look at to see that it is still the one: the game puts a new future in place when it replaces a chunk. */
public record FoundChunk(int x, int z, ChunkStatus allowed, AtomicReferenceArray<CompletableFuture<ChunkResult<ChunkAccess>>> futures,
        CompletableFuture<ChunkResult<ChunkAccess>> future, ChunkAccess chunk) {
    public boolean holds() {
        return this.futures.get(this.allowed.getIndex()) == this.future;
    }
}
