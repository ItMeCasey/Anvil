package com.itmecasey.anvil.mixin.logic.light_storage;

import com.itmecasey.anvil.logic.LightParts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.lighting.BlockLightSectionStorage$BlockDataLayerStorageMap")
public abstract class BlockDataMixin implements LightParts.Holder {
    @Inject(method = "copy()Lnet/minecraft/world/level/lighting/BlockLightSectionStorage$BlockDataLayerStorageMap;", at = @At("RETURN"))
    private void anvil$copy(CallbackInfoReturnable<Object> cir) {
        ((LightParts.Holder) cir.getReturnValue()).anvil$use(this.anvil$parts().copy());
    }
}
