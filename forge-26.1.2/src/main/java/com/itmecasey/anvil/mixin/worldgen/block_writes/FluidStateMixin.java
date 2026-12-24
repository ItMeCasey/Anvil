package com.itmecasey.anvil.mixin.worldgen.block_writes;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FluidState.class)
public abstract class FluidStateMixin {
    /** 0 not asked yet, 1 empty, 2 a fluid. */
    @Unique private byte anvil$empty;

    @Shadow
    public abstract Fluid getType();

    /**
     * @author ItMeCasey
     * @reason asked for every block placed or read; the answer never changes
     */
    @Overwrite
    public boolean isEmpty() {
        byte empty = this.anvil$empty;
        if (empty == 0) {
            this.anvil$empty = empty = (byte) (((FluidInvoker) this.getType()).anvil$isEmpty() ? 1 : 2);
        }
        return empty == 1;
    }
}
