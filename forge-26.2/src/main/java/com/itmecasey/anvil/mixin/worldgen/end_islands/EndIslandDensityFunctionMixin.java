package com.itmecasey.anvil.mixin.worldgen.end_islands;

import com.itmecasey.anvil.worldgen.IslandMemory;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$EndIslandDensityFunction")
public abstract class EndIslandDensityFunctionMixin {
    /** The caller only asks whether the value is below -0.9. */
    @Redirect(method = "getHeightValue", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/synth/SimplexNoise;getValue(DD)D"))
    private static double anvil$island(SimplexNoise noise, double x, double z) {
        return ((IslandMemory.Holder) noise).anvil$islands().island(noise, x, z) ? -1.0 : 0.0;
    }
}
