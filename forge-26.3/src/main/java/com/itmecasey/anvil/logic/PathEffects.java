package com.itmecasey.anvil.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraftforge.common.extensions.IForgeBlock;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.fluids.FluidType;
import org.jspecify.annotations.Nullable;

/** What a block does to the path type of the place next to it: usually nothing. */
public final class PathEffects {
    /** Nothing. */
    public static final Object NONE = new Object();
    /** A mod decides, so it is asked every time. */
    public static final Object ASK = new Object();
    /** Goes up when tags change, because fire is a tag. */
    public static volatile int tags;

    private static final ClassValue<Boolean> OWN_RULE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            Class<?> state = IForgeBlock.class.isAssignableFrom(type) ? BlockState.class : FluidState.class;
            Class<?> owner = Overrides.owner(type, "getAdjacentBlockPathType", PathType.class, state, BlockGetter.class, BlockPos.class, Mob.class, PathType.class);
            return owner != Block.class && owner != Fluid.class && owner != FluidType.class;
        }
    };

    static {
        TagsUpdatedEvent.BUS.addListener((TagsUpdatedEvent event) -> tags++);
    }

    private PathEffects() {
    }

    /** On the game's cache of path types: NONE, ASK or a PathType. */
    public interface Cache {
        Object anvil$effect(BlockGetter level, BlockPos pos);

        /** The block there changed. The game's own path type may stay until clients are told; what it does to its neighbors is asked fresh. */
        void anvil$changed(BlockPos pos);
    }

    public interface Region {
        /** Whether the chunks one block around this column are there. */
        boolean anvil$loadedAround(int x, int z);
    }

    public static Object of(BlockGetter level, BlockPos pos, PathType own) {
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (OWN_RULE.get(state.getBlock().getClass()) || OWN_RULE.get(fluid.getType().getClass()) || OWN_RULE.get(fluid.getFluidType().getClass())) {
            return ASK;
        }
        PathType effect = ask(level, pos, own, null);
        return effect == null ? NONE : effect;
    }

    /** The rule of WalkNodeEvaluator.checkNeighbourBlocks for one neighbor. */
    public static @Nullable PathType ask(BlockGetter level, BlockPos pos, PathType own, @Nullable PathType original) {
        BlockState state = level.getBlockState(pos);
        PathType fromBlock = state.getAdjacentBlockPathType(level, pos, null, original);
        if (fromBlock != null) {
            return fromBlock;
        }
        PathType fromFluid = state.getFluidState().getAdjacentBlockPathType(level, pos, null, original);
        if (fromFluid != null) {
            return fromFluid;
        }
        if (own == PathType.DAMAGING) {
            return PathType.DAMAGING_IN_NEIGHBOR;
        }
        if (own == PathType.FIRE || own == PathType.LAVA) {
            return PathType.FIRE_IN_NEIGHBOR;
        }
        if (own == PathType.WATER) {
            return PathType.WATER_BORDER;
        }
        return own == PathType.DAMAGE_CAUTIOUS ? PathType.DAMAGE_CAUTIOUS : null;
    }
}
