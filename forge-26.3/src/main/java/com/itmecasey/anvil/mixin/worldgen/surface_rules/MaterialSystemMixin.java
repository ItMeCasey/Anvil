package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.BiomeColumns;
import com.itmecasey.anvil.worldgen.SurfacePlan;
import com.itmecasey.anvil.worldgen.SurfaceRun;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MaterialSystem.class)
public abstract class MaterialSystemMixin {
    @Unique private volatile @Nullable SurfacePlan anvil$plan;

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;compile(Lnet/minecraft/world/level/levelgen/material/MaterialRuleContext;)Lnet/minecraft/world/level/levelgen/material/rule/RuleEvaluator;"))
    private RuleEvaluator anvil$run(MaterialRule rules, MaterialRuleContext context, @Local(argsOnly = true) BiomeManager biomes) {
        SurfacePlan plan = this.anvil$plan;
        if (plan == null || plan.source != rules) {
            this.anvil$plan = plan = new SurfacePlan(rules);
        }
        return new SurfaceRun(plan, context, new BiomeColumns(biomes));
    }
}
