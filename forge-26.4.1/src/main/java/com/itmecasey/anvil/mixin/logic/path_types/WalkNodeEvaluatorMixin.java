package com.itmecasey.anvil.mixin.logic.path_types;

import com.itmecasey.anvil.logic.PathEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin {
    /** The same 24 neighbors in the same order; what each one does is remembered instead of asked again. */
    @Inject(method = "checkNeighbourBlocks", at = @At("HEAD"), cancellable = true)
    private static void anvil$neighbors(PathfindingContext context, int x, int y, int z, PathType original, CallbackInfoReturnable<PathType> cir) {
        CollisionGetter level = context.level();
        if (!(((PathfindingContextAccessor) context).anvil$cache() instanceof PathEffects.Cache cache)
                || !(level instanceof PathEffects.Region region ? region.anvil$loadedAround(x, z) : level instanceof Level)) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    Object effect = cache.anvil$effect(level, pos.set(x + dx, y + dy, z + dz));
                    if (effect == PathEffects.ASK) {
                        effect = PathEffects.ask(level, pos.immutable(), context.getPathTypeFromState(x + dx, y + dy, z + dz), original);
                    }
                    if (effect instanceof PathType type) {
                        cir.setReturnValue(type);
                        return;
                    }
                }
            }
        }
        cir.setReturnValue(original);
    }
}
