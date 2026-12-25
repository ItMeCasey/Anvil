package com.itmecasey.anvil.mixin.culling.quad_hashes;

import com.itmecasey.anvil.culling.DrawBatching;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Terrain looks up every quad it adds by its content; a quad never changes, so its hash is worked out once. */
@Mixin(BakedQuad.class)
public abstract class BakedQuadMixin {
    /** 0: not worked out yet. Two threads at once work out the same number. */
    @Unique private int anvil$hash;

    @WrapMethod(method = "hashCode")
    private int anvil$once(Operation<Integer> original) {
        int hash = this.anvil$hash;
        if (hash == 0 || !DrawBatching.hashes) {
            this.anvil$hash = hash = original.call();
        }
        return hash;
    }
}
