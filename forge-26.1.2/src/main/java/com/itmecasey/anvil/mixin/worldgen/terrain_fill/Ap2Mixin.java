package com.itmecasey.anvil.mixin.worldgen.terrain_fill;

import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$Ap2")
public abstract class Ap2Mixin {
    /** The limits of the second argument. Each question walks the whole tree below it, and MIN and MAX ask at every block. */
    @Unique private double anvil$min = Double.NaN;
    @Unique private double anvil$max = Double.NaN;

    @Redirect(method = {"compute", "fillArray"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction;minValue()D"))
    private double anvil$min(DensityFunction second) {
        double min = this.anvil$min;
        return min == min ? min : (this.anvil$min = second.minValue());
    }

    @Redirect(method = {"compute", "fillArray"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction;maxValue()D"))
    private double anvil$max(DensityFunction second) {
        double max = this.anvil$max;
        return max == max ? max : (this.anvil$max = second.maxValue());
    }
}
