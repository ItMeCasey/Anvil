package com.itmecasey.anvil.mixin.logic.chunk_lookup;

import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nearly every block the server reads goes through here. The game remembers the last four chunks; this remembers 32 by 32, and forgets them when the game forgets its four.
 * Only chunks that something lasting keeps loaded: a chunk held by nothing but these questions needs the game's own way, which renews its ticket.
 */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
    @Unique private static final int ANVIL$SLOTS = 1024;

    @Shadow @Final private Thread mainThread;

    @Unique private final long[] anvil$places = new long[ANVIL$SLOTS];
    @Unique private final LevelChunk[] anvil$chunks = new LevelChunk[ANVIL$SLOTS];
    /** The slots in use, so forgetting costs nothing when little was remembered. */
    @Unique private final int[] anvil$used = new int[ANVIL$SLOTS];
    @Unique private int anvil$count;

    @Unique
    private @Nullable LevelChunk anvil$known(int x, int z) {
        int slot = (z & 31) << 5 | x & 31;
        return this.anvil$places[slot] == ChunkPos.pack(x, z) ? this.anvil$chunks[slot] : null;
    }

    @Unique
    private void anvil$keep(int x, int z, @Nullable ChunkAccess found) {
        if (found == null || found.getClass() != LevelChunk.class || Thread.currentThread() != this.mainThread) {
            return;
        }
        LevelChunk chunk = (LevelChunk) found;
        int slot = (z & 31) << 5 | x & 31;
        FullChunkStatus status = chunk.getFullStatus();
        if (this.anvil$chunks[slot] == chunk || status == null || !status.isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
            return;
        }
        if (this.anvil$chunks[slot] == null) {
            this.anvil$used[this.anvil$count++] = slot;
        }
        this.anvil$places[slot] = ChunkPos.pack(x, z);
        this.anvil$chunks[slot] = chunk;
    }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("HEAD"), cancellable = true)
    private void anvil$again(int x, int z, ChunkStatus wanted, boolean load, CallbackInfoReturnable<@Nullable ChunkAccess> cir) {
        if (wanted == ChunkStatus.FULL && Thread.currentThread() == this.mainThread) {
            LevelChunk chunk = this.anvil$known(x, z);
            if (chunk != null) {
                cir.setReturnValue(chunk);
            }
        }
    }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("RETURN"))
    private void anvil$found(int x, int z, ChunkStatus wanted, boolean load, CallbackInfoReturnable<@Nullable ChunkAccess> cir) {
        if (wanted == ChunkStatus.FULL) {
            this.anvil$keep(x, z, cir.getReturnValue());
        }
    }

    @Inject(method = "getChunkNow", at = @At("HEAD"), cancellable = true)
    private void anvil$againNow(int x, int z, CallbackInfoReturnable<@Nullable LevelChunk> cir) {
        if (Thread.currentThread() == this.mainThread) {
            LevelChunk chunk = this.anvil$known(x, z);
            if (chunk != null) {
                cir.setReturnValue(chunk);
            }
        }
    }

    @Inject(method = "clearCache", at = @At("HEAD"))
    private void anvil$forget(CallbackInfo ci) {
        for (int i = 0; i < this.anvil$count; i++) {
            this.anvil$chunks[this.anvil$used[i]] = null;
        }
        this.anvil$count = 0;
    }
}
