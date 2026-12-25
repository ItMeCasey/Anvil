package com.itmecasey.anvil.mixin.logic.fluid_spread;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks near the source are kept in a small grid instead of a hash map. */
@Mixin(targets = "net.minecraft.world.level.material.FlowingFluid$SpreadContext")
public abstract class SpreadContextMixin {
    @Unique private static final int ANVIL$REACH = 5;
    @Unique private static final int ANVIL$SIZE = ANVIL$REACH * 2 + 1;

    @Shadow @Final private BlockGetter level;
    @Unique private final BlockState[] anvil$grid = new BlockState[ANVIL$SIZE * ANVIL$SIZE];

    @Inject(method = "getBlockState(Lnet/minecraft/core/BlockPos;S)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), cancellable = true)
    private void anvil$fromGrid(BlockPos pos, short key, CallbackInfoReturnable<BlockState> cir) {
        int x = (key >> 8 & 255) - 128 + ANVIL$REACH;
        int z = (key & 255) - 128 + ANVIL$REACH;
        if (x < 0 || x >= ANVIL$SIZE || z < 0 || z >= ANVIL$SIZE) {
            return;
        }
        int index = x * ANVIL$SIZE + z;
        BlockState state = this.anvil$grid[index];
        if (state == null) {
            state = this.level.getBlockState(pos);
            this.anvil$grid[index] = state;
        }
        cir.setReturnValue(state);
    }
}
