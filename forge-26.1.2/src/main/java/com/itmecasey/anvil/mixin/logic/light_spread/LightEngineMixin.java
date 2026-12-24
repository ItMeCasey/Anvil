package com.itmecasey.anvil.mixin.logic.light_spread;

import com.itmecasey.anvil.logic.LightSpread;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.SkyLightEngine;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightEngine.class)
public abstract class LightEngineMixin {
    @Shadow @Final private LongArrayFIFOQueue decreaseQueue;
    @Shadow @Final private LongArrayFIFOQueue increaseQueue;

    @Unique private @Nullable LightSpread anvil$spread;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void anvil$create(LightChunkGetter chunkSource, LayerLightSectionStorage<?> storage, CallbackInfo ci) {
        Object self = this;
        // Another kind of engine keeps its own way.
        if (self instanceof SkyLightEngine || self instanceof BlockLightEngine) {
            this.anvil$spread = new LightSpread(chunkSource, (LightSpread.Storage) storage, self instanceof SkyLightEngine);
        }
    }

    @Inject(method = "propagateDecreases", at = @At("HEAD"), cancellable = true)
    private void anvil$decreases(CallbackInfoReturnable<Integer> cir) {
        if (this.anvil$spread != null) {
            cir.setReturnValue(this.anvil$spread.decrease(this.decreaseQueue, this.increaseQueue));
        }
    }

    @Inject(method = "propagateIncreases", at = @At("HEAD"), cancellable = true)
    private void anvil$increases(CallbackInfoReturnable<Integer> cir) {
        if (this.anvil$spread != null) {
            cir.setReturnValue(this.anvil$spread.increase());
        }
    }
}
