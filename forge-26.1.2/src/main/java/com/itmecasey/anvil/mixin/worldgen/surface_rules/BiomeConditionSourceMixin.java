package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.SurfacePlan;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$BiomeConditionSource")
public abstract class BiomeConditionSourceMixin implements SurfacePlan.BiomeSource {
    @Shadow @Final private List<ResourceKey<Biome>> biomes;

    @Override
    public List<ResourceKey<Biome>> anvil$biomes() {
        return this.biomes;
    }
}
