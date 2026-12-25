package com.itmecasey.anvil.mixin.memory.quads;

import com.itmecasey.anvil.memory.Quads;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(QuadCollection.Builder.class)
public abstract class QuadBuilderMixin {
    @ModifyVariable(method = {"addCulledFace", "addUnculledFace"}, at = @At("HEAD"), argsOnly = true)
    private BakedQuad anvil$shareQuad(BakedQuad quad) {
        return Quads.share(quad);
    }

    @Inject(method = "build", at = @At("RETURN"), cancellable = true)
    private void anvil$shareList(CallbackInfoReturnable<QuadCollection> cir) {
        cir.setReturnValue(Quads.share(cir.getReturnValue()));
    }
}
