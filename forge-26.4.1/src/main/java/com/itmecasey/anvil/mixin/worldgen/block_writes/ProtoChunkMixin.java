package com.itmecasey.anvil.mixin.worldgen.block_writes;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProtoChunk.class)
public abstract class ProtoChunkMixin {
    @Unique private static final Heightmap.Types[] ANVIL$FINAL = ChunkStatus.FINAL_HEIGHTMAPS.toArray(new Heightmap.Types[0]);
    @Unique private static final Heightmap.Types[] ANVIL$EARLY = {Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG};

    @Shadow
    public abstract ChunkStatus getPersistedStatus();

    @ModifyExpressionValue(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState anvil$old(BlockState oldState, @Share("old") LocalRef<BlockState> old) {
        old.set(oldState);
        return oldState;
    }

    /** With all height maps in place, which is nearly always, updates them without walking two sets. */
    @Inject(method = "setBlockState", cancellable = true, at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/level/chunk/ProtoChunk;getPersistedStatus()Lnet/minecraft/world/level/chunk/status/ChunkStatus;"))
    private void anvil$updateHeights(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir, @Share("old") LocalRef<BlockState> old) {
        Set<Heightmap.Types> wanted = this.getPersistedStatus().heightmapsAfter();
        Heightmap.Types[] types = wanted == ChunkStatus.FINAL_HEIGHTMAPS ? ANVIL$FINAL : wanted.size() == 2 && wanted.contains(ANVIL$EARLY[0]) && wanted.contains(ANVIL$EARLY[1]) ? ANVIL$EARLY : null;
        if (types == null) {
            return;
        }
        ChunkAccess chunk = (ChunkAccess) (Object) this;
        for (Heightmap.Types type : types) {
            if (!chunk.hasPrimedHeightmap(type)) {
                return;
            }
        }
        for (Heightmap.Types type : types) {
            chunk.getOrCreateHeightmapUnprimed(type).update(pos.getX() & 15, pos.getY(), pos.getZ() & 15, state);
        }
        cir.setReturnValue(old.get());
    }
}
