package com.itmecasey.anvil.forge.dev;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import net.minecraft.world.level.levelgen.placement.CaveSurface;

/** Surface rules as another mod would add them: Anvil's plan does not know their class. */
final class ForeignRules {
    private ForeignRules() {
    }

    /** The game's rules behind a class of our own, so everything below it runs as the game wrote it. */
    static MaterialRule wrap(MaterialRule rules) {
        return new MaterialRule() {
            @Override
            public RuleEvaluator compile(MaterialRuleContext context) {
                return rules.compile(context);
            }

            @Override
            public MapCodec<? extends MaterialRule> codec() {
                throw new UnsupportedOperationException();
            }
        };
    }

    /** A rule that never places a block, but asks for a biome and a depth through the game's own context. */
    static MaterialRule never() {
        return wrap(MaterialRules.ifTrue(MaterialRules.stoneDepthCheck(0, false, CaveSurface.FLOOR), MaterialRules.ifTrue(MaterialRules.temperature(),
                MaterialRules.ifTrue(MaterialRules.not(MaterialRules.temperature()), MaterialRules.bandlands()))));
    }
}
