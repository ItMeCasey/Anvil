package com.itmecasey.anvil.mixin.culling.terrain_blocks;

import com.itmecasey.anvil.culling.DrawBatching;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A region is a copy that never changes and is asked for the same blocks many times: the section and two blocks around it are remembered. */
@Mixin(RenderSectionRegion.class)
public abstract class RenderSectionRegionMixin {
    @Unique private static final int ANVIL$SIZE = 20;
    @Shadow @Final private int minSectionX;
    @Shadow @Final private int minSectionY;
    @Shadow @Final private int minSectionZ;
    @Unique private BlockState @Nullable [] anvil$states;

    @Unique
    private int anvil$slot(BlockPos pos) {
        int x = pos.getX() - (this.minSectionX << 4) - 14;
        int y = pos.getY() - (this.minSectionY << 4) - 14;
        int z = pos.getZ() - (this.minSectionZ << 4) - 14;
        return x >= 0 && x < ANVIL$SIZE && y >= 0 && y < ANVIL$SIZE && z >= 0 && z < ANVIL$SIZE ? (y * ANVIL$SIZE + z) * ANVIL$SIZE + x : -1;
    }

    @WrapMethod(method = "getBlockState")
    private BlockState anvil$remember(BlockPos pos, Operation<BlockState> original) {
        int slot = DrawBatching.terrain ? this.anvil$slot(pos) : -1;
        if (slot < 0) {
            return original.call(pos);
        }
        BlockState[] states = this.anvil$states;
        if (states == null) {
            this.anvil$states = states = new BlockState[ANVIL$SIZE * ANVIL$SIZE * ANVIL$SIZE];
        }
        BlockState state = states[slot];
        if (state == null) {
            states[slot] = state = original.call(pos);
        }
        return state;
    }

    @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true)
    private void anvil$fluid(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
        if (DrawBatching.terrain) {
            cir.setReturnValue(((RenderSectionRegion) (Object) this).getBlockState(pos).getFluidState());
        }
    }
}
