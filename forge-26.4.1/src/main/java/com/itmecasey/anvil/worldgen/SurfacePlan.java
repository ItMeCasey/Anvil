package com.itmecasey.anvil.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.condition.NotCondition;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.ConditionRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import org.jspecify.annotations.Nullable;

/**
 * The surface rules of a world as one tree in which equal conditions are one object. The game makes a new condition object for every place
 * a condition is used, so it works out the same biome or depth question again and again. Rules and conditions of other mods stay as they are.
 */
public final class SurfacePlan {
    public interface Holder {
        SurfacePlan anvil$plan(MaterialRule rules);
    }

    static final int STATE = 0;
    static final int SEQUENCE = 1;
    static final int TEST = 2;
    static final int FOREIGN = 3;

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

    public final MaterialRule source;
    final Node root;
    final List<MaterialCondition> conditions = new ArrayList<>();
    final List<MaterialRule> foreignRules = new ArrayList<>();
    private final Map<MaterialCondition, Integer> known = new HashMap<>();

    public SurfacePlan(MaterialRule source) {
        this.source = source;
        this.root = node(source);
        this.known.clear();
    }

    private Node node(MaterialRule rule) {
        while (rule instanceof MaterialRule.HolderHolder named) {
            rule = named.holder().value();
        }
        if (rule instanceof BlockRule block) {
            return new Node(STATE, block.resultState(), 0);
        }
        if (rule instanceof SequenceRule sequence) {
            return new Node(SEQUENCE, null, 0, sequence.sequence().stream().map(this::node).toArray(Node[]::new));
        }
        if (rule instanceof ConditionRule test) {
            return new Node(TEST, null, condition(test.ifTrue()), node(test.thenRun()));
        }
        this.foreignRules.add(rule);
        return new Node(FOREIGN, null, this.foreignRules.size() - 1);
    }

    private static MaterialCondition plain(MaterialCondition condition) {
        while (condition instanceof MaterialCondition.HolderHolder named) {
            condition = named.holder().value();
        }
        return condition;
    }

    private int condition(MaterialCondition named) {
        MaterialCondition condition = plain(named);
        Integer index = this.known.get(condition);
        if (index == null) {
            // The target of a "not" comes first, so a run can link to it.
            if (condition instanceof NotCondition not) {
                condition(not.target());
            }
            index = this.conditions.size();
            this.conditions.add(condition);
            this.known.put(condition, index);
        }
        return index;
    }

    int indexOf(MaterialCondition condition) {
        return this.conditions.indexOf(plain(condition));
    }
}
