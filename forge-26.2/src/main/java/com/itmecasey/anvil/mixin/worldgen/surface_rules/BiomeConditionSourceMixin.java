package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.SurfacePlan;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$BiomeConditionSource")
public abstract class BiomeConditionSourceMixin implements SurfacePlan.BiomeSource {
}
