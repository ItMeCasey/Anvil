package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Both numbers grow whenever the context moves to another column, or another block. */
@Mixin(MaterialRuleContext.class)
public interface MaterialRuleContextAccessor {
    @Accessor("lastUpdateXZ")
    long anvil$column();

    @Accessor("lastUpdateY")
    long anvil$block();
}
