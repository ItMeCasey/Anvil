package com.itmecasey.anvil.mixin.logic.random_ticks;

import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Level.class)
public interface LevelRandomAccessor {
    @Accessor("randValue")
    int anvil$getRandValue();

    @Accessor("randValue")
    void anvil$setRandValue(int value);
}
