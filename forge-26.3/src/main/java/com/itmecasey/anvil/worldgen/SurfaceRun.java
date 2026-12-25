package com.itmecasey.anvil.worldgen;

import com.itmecasey.anvil.mixin.worldgen.surface_rules.MaterialRuleContextAccessor;
import java.util.Set;
import java.util.function.DoubleSupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.condition.BiomeCondition;
import net.minecraft.world.level.levelgen.material.condition.ConditionEvaluator;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.condition.NoiseThresholdCondition;
import net.minecraft.world.level.levelgen.material.condition.NotCondition;
import net.minecraft.world.level.levelgen.material.condition.StoneDepthCondition;
import net.minecraft.world.level.levelgen.material.condition.TemperatureCondition;
import net.minecraft.world.level.levelgen.material.condition.VerticalGradientCondition;
import net.minecraft.world.level.levelgen.material.condition.WaterCondition;
import net.minecraft.world.level.levelgen.material.condition.YCondition;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import net.minecraft.world.level.levelgen.placement.CaveSurface;
import org.jspecify.annotations.Nullable;

/** A surface plan at work on one chunk. The game moves the context from block to block; this reads the block's place and depth from it. */
public final class SurfaceRun implements RuleEvaluator {
    private static final int FOREIGN = 0;
    private static final int NOT = 1;
    private static final int BIOME = 2;
    private static final int NOISE = 3;
    private static final int GRADIENT = 4;
    private static final int WATER = 5;
    private static final int HEIGHT = 6;
    private static final int DEPTH = 7;
    private static final int TEMPERATURE = 8;
    private static final int KNOWN = 9;

    private static final class Test {
        int kind;
        int first;
        int second;
        boolean flag;
        double min;
        double max;
        DoubleSupplier noise;
        PositionalRandomFactory random;
        Test target;
        HolderSet<Biome> biomes;
        ConditionEvaluator foreign;
        /** The block or the biome the value was worked out for. */
        long step = Long.MIN_VALUE;
        Holder<Biome> biome;
        boolean value;
    }

    private final SurfacePlan plan;
    private final MaterialRuleContext context;
    private final MaterialRuleContextAccessor moves;
    private final BiomeColumns columns;
    private final Test[] tests;
    private final RuleEvaluator[] foreignRules;
    private long biomeStep = Long.MIN_VALUE;
    private Holder<Biome> biome;

    public SurfaceRun(SurfacePlan plan, MaterialRuleContext context, BiomeColumns columns) {
        this.plan = plan;
        this.context = context;
        this.moves = (MaterialRuleContextAccessor) (Object) context;
        this.columns = columns;
        this.tests = new Test[plan.conditions.size()];
        for (int i = 0; i < this.tests.length; i++) {
            this.tests[i] = test(plan.conditions.get(i));
        }
        this.foreignRules = new RuleEvaluator[plan.foreignRules.size()];
        for (int i = 0; i < this.foreignRules.length; i++) {
            this.foreignRules[i] = plan.foreignRules.get(i).compile(context);
        }
    }

    private Test test(MaterialCondition condition) {
        Test test = new Test();
        if (condition instanceof NotCondition not) {
            test.kind = NOT;
            test.target = this.tests[this.plan.indexOf(not.target())];
        } else if (condition instanceof BiomeCondition biome) {
            test.kind = BIOME;
            test.biomes = biome.biomes();
            Set<Holder<Biome>> possible = this.context.possibleBiomes();
            if (possible != null) {
                long matching = possible.stream().filter(test.biomes::contains).count();
                if (matching == 0 || matching == possible.size()) {
                    test.kind = KNOWN;
                    test.value = matching != 0;
                }
            }
        } else if (condition instanceof NoiseThresholdCondition noise) {
            test.kind = NOISE;
            // The context keeps one value per noise and column, or block for a 3D one.
            test.noise = this.context.getNoiseSampler(noise.noise(), noise.is3d());
            test.min = noise.minThreshold();
            test.max = noise.maxThreshold();
        } else if (condition instanceof VerticalGradientCondition gradient) {
            test.kind = GRADIENT;
            test.first = this.context.resolveAnchorY(gradient.trueAtAndBelow());
            test.second = this.context.resolveAnchorY(gradient.falseAtAndAbove());
            test.random = this.context.getOrCreateRandomFactory(gradient.randomName());
        } else if (condition instanceof WaterCondition water) {
            test.kind = WATER;
            test.first = water.offset();
            test.second = water.surfaceDepthMultiplier();
            test.flag = water.addStoneDepth();
        } else if (condition instanceof YCondition height) {
            test.kind = HEIGHT;
            test.first = this.context.resolveAnchorY(height.anchor());
            test.second = height.surfaceDepthMultiplier();
            test.flag = height.addStoneDepth();
        } else if (condition instanceof StoneDepthCondition depth) {
            test.kind = DEPTH;
            test.first = 1 + depth.offset();
            test.second = depth.secondaryDepthRange();
            test.flag = depth.addSurfaceDepth();
            test.value = depth.surfaceType() == CaveSurface.CEILING;
        } else if (condition == TemperatureCondition.INSTANCE) {
            test.kind = TEMPERATURE;
        } else {
            test.kind = FOREIGN;
            test.foreign = condition.compile(this.context);
        }
        return test;
    }

    @Override
    public @Nullable BlockState tryApply(int blockX, int blockY, int blockZ) {
        return apply(this.plan.root, blockX, blockY, blockZ);
    }

    private @Nullable BlockState apply(SurfacePlan.Node node, int blockX, int blockY, int blockZ) {
        while (node.kind == SurfacePlan.TEST) {
            if (!passes(this.tests[node.index])) {
                return null;
            }
            node = node.children[0];
        }
        if (node.kind == SurfacePlan.SEQUENCE) {
            for (SurfacePlan.Node child : node.children) {
                BlockState state = apply(child, blockX, blockY, blockZ);
                if (state != null) {
                    return state;
                }
            }
            return null;
        }
        return node.kind == SurfacePlan.STATE ? node.state : this.foreignRules[node.index].tryApply(blockX, blockY, blockZ);
    }

    private Holder<Biome> biome() {
        long step = this.moves.anvil$block();
        if (this.biomeStep != step) {
            this.biomeStep = step;
            this.biome = this.columns.at(this.context.blockX(), this.context.blockY(), this.context.blockZ());
        }
        return this.biome;
    }

    private boolean passes(Test test) {
        MaterialRuleContext context = this.context;
        switch (test.kind) {
            case NOT:
                return !passes(test.target);
            case BIOME:
                Holder<Biome> biome = biome();
                if (test.biome != biome) {
                    test.biome = biome;
                    test.value = test.biomes.contains(biome);
                }
                return test.value;
            case NOISE:
                double noise = test.noise.getAsDouble();
                return noise >= test.min && noise <= test.max;
            case GRADIENT:
                int blockY = context.blockY();
                if (blockY <= test.first) {
                    return true;
                }
                if (blockY >= test.second) {
                    return false;
                }
                if (test.step != this.moves.anvil$block()) {
                    test.step = this.moves.anvil$block();
                    double probability = Mth.map((double) blockY, (double) test.first, (double) test.second, 1.0, 0.0);
                    test.value = test.random.at(context.blockX(), blockY, context.blockZ()).nextFloat() < probability;
                }
                return test.value;
            case WATER:
                return context.waterHeight() == Integer.MIN_VALUE
                        || context.blockY() + (test.flag ? context.stoneDepthAbove() : 0) >= context.waterHeight() + test.first + context.surfaceDepth() * test.second;
            case HEIGHT:
                return context.blockY() + (test.flag ? context.stoneDepthAbove() : 0) >= test.first + context.surfaceDepth() * test.second;
            case DEPTH:
                int secondary = test.second == 0 ? 0 : (int) Mth.map(context.getSurfaceSecondary(), -1.0, 1.0, 0.0, (double) test.second);
                return (test.value ? context.stoneDepthBelow() : context.stoneDepthAbove()) <= test.first + (test.flag ? context.surfaceDepth() : 0) + secondary;
            case TEMPERATURE:
                if (test.step != this.moves.anvil$block()) {
                    test.step = this.moves.anvil$block();
                    test.value = biome().value().coldEnoughToSnow(context.blockPos(), context.getSeaLevel());
                }
                return test.value;
            case KNOWN:
                return test.value;
            default:
                return test.foreign.test();
        }
    }
}
