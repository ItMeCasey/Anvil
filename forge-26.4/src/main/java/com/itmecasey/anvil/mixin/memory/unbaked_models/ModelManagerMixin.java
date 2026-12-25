package com.itmecasey.anvil.mixin.memory.unbaked_models;

import com.itmecasey.anvil.memory.LoadedModels;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelManager.class)
public abstract class ModelManagerMixin {
    @Shadow private ModelBakery modelBakery;

    /** After Forge's last model event. */
    @Inject(method = "apply", at = @At("TAIL"))
    private void anvil$dropUnbaked(CallbackInfo ci) {
        ((LoadedModels) this.modelBakery).anvil$drop();
    }
}
