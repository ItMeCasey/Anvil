package com.itmecasey.anvil.mixin.startup.multipart_models;

import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StateHolder.class)
public interface StateHolderAccessor {
    @Accessor("propertyKeys")
    Property<?>[] anvil$keys();

    @Accessor("propertyValues")
    Comparable<?>[] anvil$values();
}
