package com.itmecasey.anvil.mixin.worldgen.end_islands;

import com.itmecasey.anvil.worldgen.IslandMemory;
import net.minecraft.world.level.levelgen.densityfunction.generator.EndIslandFunction;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EndIslandFunction.class)
public abstract class EndIslandFunctionMixin {
    /** The caller only asks whether the value is below -0.9. */
    @Redirect(method = "getHeightValue", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/synth/SimplexNoise;get(DD)F"))
    private static float anvil$island(SimplexNoise noise, double x, double z) {
        return ((IslandMemory.Holder) noise).anvil$islands().island(noise, x, z) ? -1.0F : 0.0F;
    }
}
