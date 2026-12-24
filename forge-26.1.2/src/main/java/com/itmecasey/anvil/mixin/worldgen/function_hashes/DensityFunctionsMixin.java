package com.itmecasey.anvil.mixin.worldgen.function_hashes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every new chunk looks up each part of the terrain formula by its content, and the hash of a part walks everything below it. */
@Mixin(targets = {
        "net.minecraft.world.level.levelgen.DensityFunctions$Ap2",
        "net.minecraft.world.level.levelgen.DensityFunctions$MulOrAdd",
        "net.minecraft.world.level.levelgen.DensityFunctions$Mapped",
        "net.minecraft.world.level.levelgen.DensityFunctions$Clamp",
        "net.minecraft.world.level.levelgen.DensityFunctions$RangeChoice",
        "net.minecraft.world.level.levelgen.DensityFunctions$ShiftedNoise",
        "net.minecraft.world.level.levelgen.DensityFunctions$WeirdScaledSampler",
        "net.minecraft.world.level.levelgen.DensityFunctions$Spline",
        "net.minecraft.world.level.levelgen.DensityFunctions$Marker",
        "net.minecraft.world.level.levelgen.DensityFunctions$HolderHolder"})
public abstract class DensityFunctionsMixin {
    @Unique private int anvil$hash;

    @Inject(method = "hashCode", at = @At("HEAD"), cancellable = true, remap = false)
    private void anvil$known(CallbackInfoReturnable<Integer> cir) {
        if (this.anvil$hash != 0) {
            cir.setReturnValue(this.anvil$hash);
        }
    }

    @Inject(method = "hashCode", at = @At("TAIL"), remap = false)
    private void anvil$remember(CallbackInfoReturnable<Integer> cir) {
        this.anvil$hash = cir.getReturnValueI();
    }
}
