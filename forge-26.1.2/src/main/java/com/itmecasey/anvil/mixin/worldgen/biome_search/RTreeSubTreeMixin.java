package com.itmecasey.anvil.mixin.worldgen.biome_search;

import com.itmecasey.anvil.worldgen.BiomeNode;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$SubTree")
public abstract class RTreeSubTreeMixin {
    /** A branch only matters when it is nearer than the best so far, so the sum stops once it is not. */
    @Redirect(method = "search", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/level/biome/Climate$DistanceMetric;distance(Lnet/minecraft/world/level/biome/Climate$RTree$Node;[J)J"))
    private long anvil$branch(@Coerce Object metric, @Coerce Object child, long[] target, @Local(ordinal = 0) long nearest) {
        return ((BiomeNode) child).anvil$distance(target, nearest);
    }
}
