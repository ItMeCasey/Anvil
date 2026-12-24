package com.itmecasey.anvil.mixin.logic.path_types;

import com.itmecasey.anvil.logic.PathEffects;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the effect on neighbors beside each path type; both are valid for the same position and as long. */
@Mixin(PathTypeCache.class)
public abstract class PathTypeCacheMixin implements PathEffects.Cache {
    @Shadow @Final private long[] positions;
    @Shadow @Final private PathType[] pathTypes;

    @Unique private final @Nullable Object[] anvil$effects = new Object[4096];
    @Unique private int anvil$tags;

    @Shadow
    private static int index(long pos) {
        throw new AssertionError();
    }

    @Shadow
    private PathType compute(BlockGetter level, BlockPos pos, int index, long key) {
        throw new AssertionError();
    }

    @Inject(method = "compute", at = @At("HEAD"))
    private void anvil$forget(BlockGetter level, BlockPos pos, int index, long key, CallbackInfoReturnable<PathType> cir) {
        this.anvil$effects[index] = null;
    }

    @Override
    public void anvil$changed(BlockPos pos) {
        this.anvil$effects[index(pos.asLong())] = null;
    }

    @Override
    public Object anvil$effect(BlockGetter level, BlockPos pos) {
        if (this.anvil$tags != PathEffects.tags) {
            this.anvil$tags = PathEffects.tags;
            Arrays.fill(this.anvil$effects, null);
        }
        long key = pos.asLong();
        int index = index(key);
        PathType own = this.positions[index] == key ? this.pathTypes[index] : null;
        if (own == null) {
            own = this.compute(level, pos, index, key);
        }
        Object effect = this.anvil$effects[index];
        if (effect == null) {
            effect = PathEffects.of(level, pos, own);
            this.anvil$effects[index] = effect;
        }
        return effect;
    }
}
