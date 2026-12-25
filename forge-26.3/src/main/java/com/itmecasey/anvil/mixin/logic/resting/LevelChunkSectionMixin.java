package com.itmecasey.anvil.mixin.logic.resting;

import com.itmecasey.anvil.logic.Resting;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionMixin implements Resting.Counted {
    @Unique private int anvil$changes;

    @Override
    public int anvil$changes() {
        return this.anvil$changes;
    }

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
    private void anvil$changed(int x, int y, int z, BlockState state, boolean lock, CallbackInfoReturnable<BlockState> cir) {
        this.anvil$changes++;
    }

    @Inject(method = {"recalcBlockCounts", "read"}, at = @At("RETURN"))
    private void anvil$allChanged(CallbackInfo ci) {
        this.anvil$changes++;
    }
}
