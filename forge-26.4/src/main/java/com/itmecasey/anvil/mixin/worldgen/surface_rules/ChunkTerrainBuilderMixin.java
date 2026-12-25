package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.SurfacePlan;
import com.itmecasey.anvil.worldgen.SurfaceRun;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkTerrainBuilder.class)
public abstract class ChunkTerrainBuilderMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;compile(Lnet/minecraft/world/level/levelgen/material/MaterialRuleContext;)Lnet/minecraft/world/level/levelgen/material/rule/RuleEvaluator;"))
    private RuleEvaluator anvil$run(MaterialRule rules, MaterialRuleContext context, @Local(argsOnly = true) RandomState random) {
        return new SurfaceRun(((SurfacePlan.Holder) random.materialSystem()).anvil$plan(rules), context);
    }
}
