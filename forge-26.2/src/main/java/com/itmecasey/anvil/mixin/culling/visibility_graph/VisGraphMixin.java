package com.itmecasey.anvil.mixin.culling.visibility_graph;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.OpenRows;
import java.util.BitSet;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VisGraph.class)
public abstract class VisGraphMixin {
    @Shadow @Final private BitSet bitSet;
    @Shadow private int empty;

    /** Which sides of the section see each other, found 16 blocks at a time. */
    @Inject(method = "resolve", at = @At("HEAD"), cancellable = true)
    private void anvil$byRows(CallbackInfoReturnable<VisibilitySet> cir) {
        if (DrawBatching.terrain && 4096 - this.empty >= 256 && this.empty != 0) {
            cir.setReturnValue(new OpenRows(this.bitSet).resolve());
        }
    }
}
