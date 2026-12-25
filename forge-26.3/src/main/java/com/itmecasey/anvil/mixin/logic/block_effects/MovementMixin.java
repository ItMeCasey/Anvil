package com.itmecasey.anvil.mixin.logic.block_effects;

import com.itmecasey.anvil.logic.Moved;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.minecraft.world.entity.Entity$Movement")
public abstract class MovementMixin implements Moved {
}
