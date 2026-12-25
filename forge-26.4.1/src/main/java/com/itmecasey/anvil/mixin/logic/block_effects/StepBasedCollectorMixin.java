package com.itmecasey.anvil.mixin.logic.block_effects;

import net.minecraft.world.entity.InsideBlockEffectApplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every entity empties ten lists per tick; nearly always nothing was put into them. */
@Mixin(InsideBlockEffectApplier.StepBasedCollector.class)
public abstract class StepBasedCollectorMixin {
    @Unique private boolean anvil$filled;

    @Inject(method = {"apply", "runBefore", "runAfter"}, at = @At("HEAD"))
    private void anvil$fill(CallbackInfo ci) {
        this.anvil$filled = true;
    }

    @Inject(method = "flushStep", at = @At("HEAD"), cancellable = true)
    private void anvil$skip(CallbackInfo ci) {
        if (!this.anvil$filled) {
            ci.cancel();
        }
        this.anvil$filled = false;
    }
}
