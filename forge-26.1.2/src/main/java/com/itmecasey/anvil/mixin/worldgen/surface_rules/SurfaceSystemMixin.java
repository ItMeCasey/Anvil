package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.BiomeColumns;
import com.itmecasey.anvil.worldgen.SurfacePlan;
import com.itmecasey.anvil.worldgen.SurfaceRun;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SurfaceSystem.class)
public abstract class SurfaceSystemMixin {
    @Unique private volatile @Nullable SurfacePlan anvil$plan;

    /** The game's rule objects are not made: every use of them below goes to the run. */
    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object anvil$start(SurfaceRules.RuleSource source, Object context, @Local(argsOnly = true) BiomeManager biomes, @Share("run") LocalRef<SurfaceRun> run) {
        SurfacePlan plan = this.anvil$plan;
        if (plan == null || plan.source != source) {
            this.anvil$plan = plan = new SurfacePlan(source);
        }
        run.set(new SurfaceRun(plan, (SurfacePlan.Context) context, new BiomeColumns(biomes)));
        return null;
    }

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/BiomeManager;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> anvil$biome(BiomeManager biomes, BlockPos pos, @Share("run") LocalRef<SurfaceRun> run) {
        return run.get().biomeAt(pos);
    }

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/SurfaceRules$Context;updateXZ(II)V"))
    private void anvil$column(@Coerce Object context, int blockX, int blockZ, @Share("run") LocalRef<SurfaceRun> run) {
        run.get().column(blockX, blockZ);
    }

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/SurfaceRules$Context;updateY(IIIIII)V"))
    private void anvil$block(@Coerce Object context, int above, int below, int water, int blockX, int blockY, int blockZ, @Share("run") LocalRef<SurfaceRun> run) {
        run.get().block(above, below, water, blockX, blockY, blockZ);
    }

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/SurfaceRules$SurfaceRule;tryApply(III)Lnet/minecraft/world/level/block/state/BlockState;"))
    private @Nullable BlockState anvil$apply(@Coerce Object rule, int blockX, int blockY, int blockZ, @Share("run") LocalRef<SurfaceRun> run) {
        return run.get().apply();
    }
}
