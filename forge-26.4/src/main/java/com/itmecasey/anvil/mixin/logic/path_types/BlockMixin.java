package com.itmecasey.anvil.mixin.logic.path_types;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraftforge.common.extensions.IForgeBlock;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** The default of Forge's interface, as a method of the class: PathEffects can then tell a mod's own rule from it. */
@Mixin(Block.class)
public abstract class BlockMixin implements IForgeBlock {
    @Override
    public @Nullable PathType getAdjacentBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob, PathType original) {
        if (state.is(Blocks.SWEET_BERRY_BUSH)) {
            return PathType.DAMAGING_IN_NEIGHBOR;
        }
        return WalkNodeEvaluator.isBurningBlock(state) ? PathType.FIRE_IN_NEIGHBOR : null;
    }
}
