package com.itmecasey.anvil.mixin.worldgen.biome_search;

import com.itmecasey.anvil.worldgen.BiomeNode;
import java.util.List;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$Node")
public abstract class RTreeNodeMixin implements BiomeNode {
    @Shadow @Final protected Climate.Parameter[] parameterSpace;
    /** The lowest value of each parameter and the highest that still belongs to it, next to each other. */
    @Unique private long[] anvil$bounds;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void anvil$flatten(List<Climate.Parameter> parameters, CallbackInfo ci) {
        long[] bounds = new long[14];
        for (int i = 0; i < 7; i++) {
            bounds[i * 2] = this.parameterSpace[i].min();
            bounds[i * 2 + 1] = this.parameterSpace[i].max() - 1;
        }
        this.anvil$bounds = bounds;
    }

    /**
     * @author ItMeCasey
     * @reason The same sum from one array instead of seven objects
     */
    @Overwrite
    protected long distance(long[] target) {
        return anvil$distance(target, Long.MAX_VALUE);
    }

    @Override
    public long anvil$distance(long[] target, long limit) {
        long[] bounds = this.anvil$bounds;
        long distance = 0L;
        for (int i = 0; i < 7 && distance < limit; i++) {
            long value = target[i];
            long off = Math.max(Math.max(value - bounds[i * 2 + 1], bounds[i * 2] - value), 0L);
            distance += off * off;
        }
        return distance;
    }
}
