package com.itmecasey.anvil.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.placement.CaveSurface;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jspecify.annotations.Nullable;

/**
 * The surface rules of a world as one tree in which equal conditions are one object. The game makes a new condition object for every place
 * a condition is used, so it works out the same biome or depth question again and again. Rules and conditions of other mods stay as they are.
 */
public final class SurfacePlan {
    static final int STATE = 0;
    static final int SEQUENCE = 1;
    static final int TEST = 2;
    static final int FOREIGN = 3;

    /** The game's own rule and condition objects, seen through the methods they already have. */
    public interface Rule {
        @Nullable BlockState tryApply(int blockX, int blockY, int blockZ);
    }

    public interface Condition {
        boolean test();
    }

    public interface TestSource {
        SurfaceRules.ConditionSource ifTrue();

        SurfaceRules.RuleSource thenRun();
    }

    public interface SequenceSource {
        List<SurfaceRules.RuleSource> sequence();
    }

    public interface BlockSource {
        BlockState resultState();
    }

    public interface BiomeSource {
        HolderSet<Biome> biomes();
    }

    public interface NoiseSource {
        ResourceKey<NormalNoise.NoiseParameters> noise();

        double minThreshold();

        double maxThreshold();

        boolean is3d();
    }

    public interface GradientSource {
        Identifier randomName();

        VerticalAnchor trueAtAndBelow();

        VerticalAnchor falseAtAndAbove();
    }

    public interface WaterSource {
        int offset();

        int surfaceDepthMultiplier();

        boolean addStoneDepth();
    }

    public interface HeightSource {
        VerticalAnchor anchor();

        int surfaceDepthMultiplier();

        boolean addStoneDepth();
    }

    public interface DepthSource {
        int offset();

        boolean addSurfaceDepth();

        int secondaryDepthRange();

        CaveSurface surfaceType();
    }

    public interface NotSource {
        SurfaceRules.ConditionSource target();
    }

    /** SurfaceRules.Context. */
    public interface Context {
        void anvil$updateXZ(int blockX, int blockZ);

        void anvil$updateY(int stoneAbove, int stoneBelow, int waterHeight, int blockY);

        /** Every biome a block of this chunk can have, or null when not known. */
        @Nullable Set<Holder<Biome>> anvil$possibleBiomes();

        int anvil$surfaceDepth();

        double anvil$surfaceSecondary();

        int anvil$minSurfaceLevel();

        int anvil$seaLevel();

        RandomState anvil$random();

        WorldGenerationContext anvil$generation();
    }

    static final class Node {
        final int kind;
        final @Nullable BlockState state;
        final Node[] children;
        final int index;

        private Node(int kind, @Nullable BlockState state, int index, Node... children) {
            this.kind = kind;
            this.state = state;
            this.index = index;
            this.children = children;
        }
    }

    public final SurfaceRules.RuleSource source;
    final Node root;
    final List<SurfaceRules.ConditionSource> conditions = new ArrayList<>();
    final List<SurfaceRules.RuleSource> foreignRules = new ArrayList<>();
    private final Map<SurfaceRules.ConditionSource, Integer> known = new HashMap<>();

    public SurfacePlan(SurfaceRules.RuleSource source) {
        this.source = source;
        this.root = node(source);
        this.known.clear();
    }

    private Node node(SurfaceRules.RuleSource rule) {
        Object source = rule;
        if (source instanceof BlockSource block) {
            return new Node(STATE, block.resultState(), 0);
        }
        if (source instanceof SequenceSource sequence) {
            return new Node(SEQUENCE, null, 0, sequence.sequence().stream().map(this::node).toArray(Node[]::new));
        }
        if (source instanceof TestSource test) {
            return new Node(TEST, null, condition(test.ifTrue()), node(test.thenRun()));
        }
        this.foreignRules.add(rule);
        return new Node(FOREIGN, null, this.foreignRules.size() - 1);
    }

    int condition(SurfaceRules.ConditionSource source) {
        Integer index = this.known.get(source);
        if (index == null) {
            // The target of a "not" comes first, so a run can link to it.
            if ((Object) source instanceof NotSource not) {
                condition(not.target());
            }
            index = this.conditions.size();
            this.conditions.add(source);
            this.known.put(source, index);
        }
        return index;
    }

    int indexOf(SurfaceRules.ConditionSource source) {
        return this.conditions.indexOf(source);
    }
}
