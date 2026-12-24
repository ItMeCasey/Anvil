package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.BiomeColumns;
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BiomeManager.class)
public abstract class BiomeManagerMixin implements BiomeColumns.Access {
    @Shadow @Final private BiomeManager.NoiseBiomeSource noiseBiomeSource;
    @Shadow @Final private long biomeZoomSeed;

    @Override
    public BiomeManager.NoiseBiomeSource anvil$source() {
        return this.noiseBiomeSource;
    }

    @Override
    public long anvil$seed() {
        return this.biomeZoomSeed;
    }
}
