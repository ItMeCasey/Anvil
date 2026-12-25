package com.itmecasey.anvil.mixin.logic.light_storage;

import com.itmecasey.anvil.logic.LightParts;
import net.minecraft.world.level.lighting.SkyLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyLightSectionStorage.class)
public abstract class SkyLightSectionStorageMixin {
    @Inject(method = {"onNodeAdded", "onNodeRemoved"}, at = @At("HEAD"))
    private void anvil$topsChange(long sectionNode, CallbackInfo ci) {
        ((LightParts.Tops) ((LayerLightSectionStorageAccessor) this).anvil$updating()).anvil$topsChange();
    }
}
