package com.itmecasey.anvil.mixin.logic.path_types;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraftforge.common.extensions.IForgeFluid;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** The default of Forge's interface, as a method of the class: PathEffects can then tell a mod's own rule from it. */
@Mixin(Fluid.class)
public abstract class FluidMixin implements IForgeFluid {
    @Override
    public @Nullable PathType getAdjacentBlockPathType(FluidState state, BlockGetter level, BlockPos pos, @Nullable Mob mob, PathType original) {
        return this.getFluidType().getAdjacentBlockPathType(state, level, pos, mob, original);
    }
}
