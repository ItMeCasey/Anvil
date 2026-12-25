package com.itmecasey.anvil.mixin.memory.quads;

import com.itmecasey.anvil.memory.Quads;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.model.ModelBakery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ModelBakery.class)
public abstract class ModelBakeryMixin {
    @Inject(method = "bakeModels", at = @At("HEAD"))
    private void anvil$started(CallbackInfoReturnable<CompletableFuture<ModelBakery.BakingResult>> cir) {
        Quads.bakingStarted();
    }

    @Inject(method = "bakeModels", at = @At("RETURN"))
    private void anvil$finished(CallbackInfoReturnable<CompletableFuture<ModelBakery.BakingResult>> cir) {
        cir.getReturnValue().whenComplete((result, error) -> Quads.bakingFinished());
    }
}
