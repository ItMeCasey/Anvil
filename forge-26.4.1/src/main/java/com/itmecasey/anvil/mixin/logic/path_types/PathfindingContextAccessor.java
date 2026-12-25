package com.itmecasey.anvil.mixin.logic.path_types;

import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PathfindingContext.class)
public interface PathfindingContextAccessor {
    @Accessor("cache")
    @Nullable PathTypeCache anvil$cache();
}
