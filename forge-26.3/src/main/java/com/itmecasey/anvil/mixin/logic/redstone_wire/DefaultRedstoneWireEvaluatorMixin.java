package com.itmecasey.anvil.mixin.logic.redstone_wire;

import com.itmecasey.anvil.logic.WirePower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.redstone.DefaultRedstoneWireEvaluator;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultRedstoneWireEvaluator.class)
public abstract class DefaultRedstoneWireEvaluatorMixin extends RedstoneWireEvaluator {
    private DefaultRedstoneWireEvaluatorMixin(RedstoneWireBlock wire) {
        super(wire);
    }

    /** Only the game's own wire and evaluator in a real level; anything a mod has built on them keeps the game's way. */
    @Inject(method = "calculateTargetStrength", at = @At("HEAD"), cancellable = true)
    private void anvil$target(Level level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (level.getClass() == ServerLevel.class && (Object) this.getClass() == DefaultRedstoneWireEvaluator.class && this.wireBlock.getClass() == RedstoneWireBlock.class
                && !level.isDebug()) {
            cir.setReturnValue(WirePower.target((ServerLevel) level, pos, this.wireBlock));
        }
    }
}
