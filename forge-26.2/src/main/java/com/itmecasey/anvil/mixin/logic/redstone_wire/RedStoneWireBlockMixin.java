package com.itmecasey.anvil.mixin.logic.redstone_wire;

import com.itmecasey.anvil.logic.WirePower;
import net.minecraft.world.level.block.RedStoneWireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RedStoneWireBlock.class)
public abstract class RedStoneWireBlockMixin implements WirePower.Quiet {
    @Shadow private boolean shouldSignal;

    @Override
    public void anvil$shouldSignal(boolean on) {
        this.shouldSignal = on;
    }
}
