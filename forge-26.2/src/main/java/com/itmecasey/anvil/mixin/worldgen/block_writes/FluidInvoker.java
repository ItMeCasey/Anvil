package com.itmecasey.anvil.mixin.worldgen.block_writes;

import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Fluid.class)
public interface FluidInvoker {
    @Invoker("isEmpty")
    boolean anvil$isEmpty();
}
