package com.itmecasey.anvil.mixin.logic.light_storage;

import com.itmecasey.anvil.logic.LightParts;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.lighting.SkyLightSectionStorage$SkyDataLayerStorageMap")
public abstract class SkyDataMixin implements LightParts.Holder, LightParts.Tops {
    /** The last copy of the chunks' top sections; copies are only read, so they can share one. */
    @Unique private @Nullable Long2IntOpenHashMap anvil$tops;

    @Override
    public void anvil$topsChange() {
        this.anvil$tops = null;
    }

    @Redirect(method = "copy()Lnet/minecraft/world/level/lighting/SkyLightSectionStorage$SkyDataLayerStorageMap;",
            at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2IntOpenHashMap;clone()Lit/unimi/dsi/fastutil/longs/Long2IntOpenHashMap;", remap = false))
    private Long2IntOpenHashMap anvil$copyTops(Long2IntOpenHashMap tops) {
        if (this.anvil$tops == null) {
            this.anvil$tops = tops.clone();
        }
        return this.anvil$tops;
    }

    @Inject(method = "copy()Lnet/minecraft/world/level/lighting/SkyLightSectionStorage$SkyDataLayerStorageMap;", at = @At("RETURN"))
    private void anvil$copy(CallbackInfoReturnable<Object> cir) {
        ((LightParts.Holder) cir.getReturnValue()).anvil$use(this.anvil$parts().copy());
    }
}
