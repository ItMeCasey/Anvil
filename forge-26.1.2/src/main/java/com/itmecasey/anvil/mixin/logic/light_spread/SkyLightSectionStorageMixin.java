package com.itmecasey.anvil.mixin.logic.light_spread;

import com.itmecasey.anvil.logic.LightSpread;
import net.minecraft.world.level.lighting.SkyLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SkyLightSectionStorage.class)
public abstract class SkyLightSectionStorageMixin implements LightSpread.Storage {
    @Shadow protected abstract int getBottomSectionY();

    @Override
    public int anvil$bottom() {
        return this.getBottomSectionY();
    }
}
