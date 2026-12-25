package com.itmecasey.anvil.mixin.logic.fluid_spread;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The search for the nearest drop: a branch that cannot beat the drop already found is not walked. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @WrapOperation(method = "getSlopeDistance", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FlowingFluid;getSlopeDistance(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;ILnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FlowingFluid$SpreadContext;)I"))
    private int anvil$skipLongerWays(FlowingFluid self, LevelReader level, BlockPos pos, int pass, Direction from, BlockState state, @Coerce Object context,
            Operation<Integer> original, @Local(ordinal = 1) int lowest) {
        // The branch returns at least its own depth.
        return lowest <= pass ? 1000 : original.call(self, level, pos, pass, from, state, context);
    }
}
