package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.SurfacePlan;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** One per dimension, so a dimension's plan is made once. */
@Mixin(MaterialSystem.class)
public abstract class MaterialSystemMixin implements SurfacePlan.Holder {
    @Unique private volatile @Nullable SurfacePlan anvil$plan;

    @Override
    public SurfacePlan anvil$plan(MaterialRule rules) {
        SurfacePlan plan = this.anvil$plan;
        if (plan == null || plan.source != rules) {
            this.anvil$plan = plan = new SurfacePlan(rules);
        }
        return plan;
    }
}
