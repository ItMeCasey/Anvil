package com.itmecasey.anvil.worldgen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.placement.CaveSurface;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jspecify.annotations.Nullable;

/** A surface plan at work on one chunk. */
public final class SurfaceRun {
    private static final int FOREIGN = 0;
    private static final int NOT = 1;
    private static final int BIOME = 2;
    private static final int NOISE = 3;
    private static final int GRADIENT = 4;
    private static final int WATER = 5;
    private static final int HEIGHT = 6;
    private static final int DEPTH = 7;
    private static final int HOLE = 8;
    private static final int ABOVE_SURFACE = 9;
    private static final int TEMPERATURE = 10;
    private static final int KNOWN = 11;

    /** One noise at the current column, or block for a 3D one; several conditions compare the same value. */
    private static final class Sample {
        NormalNoise noise;
        boolean is3d;
        int step = -1;
        double value;
    }

    private static final class Test {
        int kind;
        int first;
        int second;
        boolean flag;
        double min;
        double max;
        Sample sample;
        PositionalRandomFactory random;
        Test target;
        HolderSet<Biome> biomes;
        SurfacePlan.Condition foreign;
        /** The step or the biome the value was worked out for. */
        int step = -1;
        Holder<Biome> biome;
        boolean value;
    }

    private final SurfacePlan plan;
    private final SurfacePlan.Context context;
    private final BiomeColumns biomes;
    private final Test[] tests;
    private final Map<Object, Sample> samples = new HashMap<>();
    private final SurfacePlan.Rule[] foreignRules;
    private boolean foreign;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int columnStep;
    private int blockStep;
    private int blockX;
    private int blockY;
    private int blockZ;
    private int surfaceDepth;
    private int stoneAbove;
    private int stoneBelow;
    private int waterHeight;
    private int biomeStep = -1;
    private Holder<Biome> biome;

    @SuppressWarnings("unchecked")
    public SurfaceRun(SurfacePlan plan, SurfacePlan.Context context, BiomeColumns biomes) {
        this.plan = plan;
        this.context = context;
        this.biomes = biomes;
        this.tests = new Test[plan.conditions.size()];
        for (int i = 0; i < this.tests.length; i++) {
            this.tests[i] = test(plan.conditions.get(i));
        }
        this.foreignRules = new SurfacePlan.Rule[plan.foreignRules.size()];
        for (int i = 0; i < this.foreignRules.length; i++) {
            SurfaceRules.RuleSource rule = plan.foreignRules.get(i);
            this.foreignRules[i] = ((Function<Object, SurfacePlan.Rule>) (Object) rule).apply(context);
            // The badlands bands only use the position.
            this.foreign |= rule != SurfaceRules.bandlands();
        }
    }

    @SuppressWarnings("unchecked")
    private Test test(SurfaceRules.ConditionSource condition) {
        Object source = condition;
        Test test = new Test();
        if (source instanceof SurfacePlan.NotSource not) {
            test.kind = NOT;
            test.target = this.tests[this.plan.indexOf(not.target())];
        } else if (source instanceof SurfacePlan.BiomeSource biome) {
            test.kind = BIOME;
            test.biomes = biome.biomes();
            Set<Holder<Biome>> possible = this.context.anvil$possibleBiomes();
            if (possible != null) {
                long matching = possible.stream().filter(test.biomes::contains).count();
                if (matching == 0 || matching == possible.size()) {
                    test.kind = KNOWN;
                    test.value = matching != 0;
                }
            }
        } else if (source instanceof SurfacePlan.NoiseSource noise) {
            test.kind = NOISE;
            test.sample = this.samples.computeIfAbsent(noise.is3d() ? List.of(noise.noise()) : noise.noise(), key -> new Sample());
            test.sample.noise = this.context.anvil$random().getOrCreateNoise(noise.noise());
            test.sample.is3d = noise.is3d();
            test.min = noise.minThreshold();
            test.max = noise.maxThreshold();
        } else if (source instanceof SurfacePlan.GradientSource gradient) {
            test.kind = GRADIENT;
            test.first = gradient.trueAtAndBelow().resolveY(this.context.anvil$generation());
            test.second = gradient.falseAtAndAbove().resolveY(this.context.anvil$generation());
            test.random = this.context.anvil$random().getOrCreateRandomFactory(gradient.randomName());
        } else if (source instanceof SurfacePlan.WaterSource water) {
            test.kind = WATER;
            test.first = water.offset();
            test.second = water.surfaceDepthMultiplier();
            test.flag = water.addStoneDepth();
        } else if (source instanceof SurfacePlan.HeightSource height) {
            test.kind = HEIGHT;
            test.first = height.anchor().resolveY(this.context.anvil$generation());
            test.second = height.surfaceDepthMultiplier();
            test.flag = height.addStoneDepth();
        } else if (source instanceof SurfacePlan.DepthSource depth) {
            test.kind = DEPTH;
            test.first = 1 + depth.offset();
            test.second = depth.secondaryDepthRange();
            test.flag = depth.addSurfaceDepth();
            test.value = depth.surfaceType() == CaveSurface.CEILING;
        } else if (source == SurfaceRules.hole()) {
            test.kind = HOLE;
        } else if (source == SurfaceRules.abovePreliminarySurface()) {
            test.kind = ABOVE_SURFACE;
        } else if (source == SurfaceRules.temperature()) {
            test.kind = TEMPERATURE;
        } else {
            test.kind = FOREIGN;
            test.foreign = ((Function<Object, SurfacePlan.Condition>) source).apply(this.context);
            // "Steep" only uses the column, which the context always knows.
            this.foreign |= source != SurfaceRules.steep();
        }
        return test;
    }

    public Holder<Biome> biomeAt(BlockPos pos) {
        return this.biomes.at(pos.getX(), pos.getY(), pos.getZ());
    }

    public void column(int blockX, int blockZ) {
        this.context.anvil$updateXZ(blockX, blockZ);
        this.surfaceDepth = this.context.anvil$surfaceDepth();
        this.blockX = blockX;
        this.blockZ = blockZ;
        this.columnStep++;
        this.blockStep++;
    }

    public void block(int stoneAbove, int stoneBelow, int waterHeight, int blockY) {
        if (this.foreign) {
            this.context.anvil$updateY(stoneAbove, stoneBelow, waterHeight, blockY);
        }
        this.blockY = blockY;
        this.stoneAbove = stoneAbove;
        this.stoneBelow = stoneBelow;
        this.waterHeight = waterHeight;
        this.blockStep++;
    }

    public @Nullable BlockState apply() {
        return apply(this.plan.root);
    }

    private @Nullable BlockState apply(SurfacePlan.Node node) {
        while (node.kind == SurfacePlan.TEST) {
            if (!passes(this.tests[node.index])) {
                return null;
            }
            node = node.children[0];
        }
        if (node.kind == SurfacePlan.SEQUENCE) {
            for (SurfacePlan.Node child : node.children) {
                BlockState state = apply(child);
                if (state != null) {
                    return state;
                }
            }
            return null;
        }
        return node.kind == SurfacePlan.STATE ? node.state : this.foreignRules[node.index].tryApply(this.blockX, this.blockY, this.blockZ);
    }

    private Holder<Biome> biome() {
        if (this.biomeStep != this.blockStep) {
            this.biomeStep = this.blockStep;
            this.biome = this.biomes.at(this.blockX, this.blockY, this.blockZ);
        }
        return this.biome;
    }

    private boolean passes(Test test) {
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
                Sample sample = test.sample;
                int step = sample.is3d ? this.blockStep : this.columnStep;
                if (sample.step != step) {
                    sample.step = step;
                    sample.value = sample.noise.getValue(this.blockX, sample.is3d ? this.blockY : 0.0, this.blockZ);
                }
                return sample.value >= test.min && sample.value <= test.max;
            case GRADIENT:
                if (this.blockY <= test.first) {
                    return true;
                }
                if (this.blockY >= test.second) {
                    return false;
                }
                if (test.step != this.blockStep) {
                    test.step = this.blockStep;
                    double probability = Mth.map((double) this.blockY, (double) test.first, (double) test.second, 1.0, 0.0);
                    test.value = test.random.at(this.blockX, this.blockY, this.blockZ).nextFloat() < probability;
                }
                return test.value;
            case WATER:
                return this.waterHeight == Integer.MIN_VALUE
                        || this.blockY + (test.flag ? this.stoneAbove : 0) >= this.waterHeight + test.first + this.surfaceDepth * test.second;
            case HEIGHT:
                return this.blockY + (test.flag ? this.stoneAbove : 0) >= test.first + this.surfaceDepth * test.second;
            case DEPTH:
                int secondary = test.second == 0 ? 0 : (int) Mth.map(this.context.anvil$surfaceSecondary(), -1.0, 1.0, 0.0, (double) test.second);
                return (test.value ? this.stoneBelow : this.stoneAbove) <= test.first + (test.flag ? this.surfaceDepth : 0) + secondary;
            case HOLE:
                return this.surfaceDepth <= 0;
            case ABOVE_SURFACE:
                return this.blockY >= this.context.anvil$minSurfaceLevel();
            case TEMPERATURE:
                if (test.step != this.blockStep) {
                    test.step = this.blockStep;
                    test.value = biome().value().coldEnoughToSnow(this.pos.set(this.blockX, this.blockY, this.blockZ), this.context.anvil$seaLevel());
                }
                return test.value;
            case KNOWN:
                return test.value;
            default:
                return test.foreign.test();
        }
    }
}
