package com.itmecasey.anvil.mixin.worldgen.block_writes;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FluidState.class)
public abstract class FluidStateMixin {
    /** 0 not asked yet, 1 empty, 2 a fluid. */
    @Unique private byte anvil$empty;

    /** Asked for every block placed or read; the answer never changes. */
    @WrapMethod(method = "isEmpty")
    private boolean anvil$isEmpty(Operation<Boolean> original) {
        if (this.anvil$empty == 0) {
            this.anvil$empty = (byte) (original.call() ? 1 : 2);
        }
        return this.anvil$empty == 1;
    }
}
