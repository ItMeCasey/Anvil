package com.itmecasey.anvil.mixin.culling.entities;

import com.itmecasey.anvil.culling.EntityCulling;
import com.itmecasey.anvil.culling.Occlusion;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Shadow private @Nullable ClientLevel level;

    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void anvil$begin(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
        Occlusion.beginFrame(this.level, camera.position());
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"))
    private void anvil$end(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
        Occlusion.endFrame();
    }

    /** Also asked for the hitbox view, outside a frame: nothing is hidden then. */
    @ModifyExpressionValue(method = "isEntityVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z"))
    private boolean anvil$behindBlocks(boolean render, @Local(argsOnly = true) Entity entity, @Local(argsOnly = true) float partialTicks) {
        return render && !EntityCulling.isHidden(entity, partialTicks);
    }
}
