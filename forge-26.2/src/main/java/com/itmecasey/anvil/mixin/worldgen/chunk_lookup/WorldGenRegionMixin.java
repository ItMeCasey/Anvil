package com.itmecasey.anvil.mixin.worldgen.chunk_lookup;

import com.itmecasey.anvil.worldgen.FoundChunk;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Trees, ores and structures read every block through this lookup, nearly always in the same few chunks. */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionMixin {
    @Shadow @Final private StaticCache2D<GenerationChunkHolder> cache;
    @Shadow @Final private ChunkAccess center;
    @Shadow @Final private ChunkStep generatingStep;

    @Unique private final FoundChunk[] anvil$found = new FoundChunk[16];

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("HEAD"), cancellable = true)
    private void anvil$again(int x, int z, ChunkStatus wanted, boolean load, CallbackInfoReturnable<@Nullable ChunkAccess> cir) {
        FoundChunk found = this.anvil$found[(x & 3) << 2 | z & 3];
        if (found != null && found.x() == x && found.z() == z && wanted.isOrBefore(found.allowed()) && found.holds()) {
            cir.setReturnValue(found.chunk());
        }
    }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("RETURN"))
    private void anvil$keep(int x, int z, ChunkStatus wanted, boolean load, CallbackInfoReturnable<@Nullable ChunkAccess> cir) {
        int slot = (x & 3) << 2 | z & 3;
        FoundChunk found = this.anvil$found[slot];
        if (found != null && found.x() == x && found.z() == z && found.chunk() == cir.getReturnValue() && found.holds()) {
            return;
        }
        var allowed = this.generatingStep.directDependencies().get(this.center.getPos().getChessboardDistance(x, z));
        var futures = ((GenerationChunkHolderAccessor) this.cache.get(x, z)).anvil$futures();
        var future = futures.get(allowed.getIndex());
        var result = future == null ? null : future.getNow(null);
        if (result != null && result.orElse(null) == cir.getReturnValue()) {
            this.anvil$found[slot] = new FoundChunk(x, z, allowed, futures, future, cir.getReturnValue());
        }
    }
}
