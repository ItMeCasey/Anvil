package com.itmecasey.anvil.mixin.culling.block_entities;

import com.itmecasey.anvil.culling.Occlusion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Shadow private @Nullable ClientLevel level;

    @Inject(method = "extractVisibleBlockEntities", at = @At("HEAD"))
    private void anvil$begin(Camera camera, float partialTick, LevelRenderState state, Frustum frustum, CallbackInfo ci) {
        Occlusion.beginFrame(this.level, camera.position());
    }

    @Inject(method = "extractVisibleBlockEntities", at = @At("RETURN"))
    private void anvil$end(Camera camera, float partialTick, LevelRenderState state, Frustum frustum, CallbackInfo ci) {
        Occlusion.endFrame();
    }

    /** Only the first of the two lists: the second holds what is drawn beyond its own block, such as beacon beams. */
    @WrapOperation(method = "extractVisibleBlockEntities", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/culling/Frustum;isVisible(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean anvil$behindBlocks(Frustum frustum, AABB box, Operation<Boolean> original, @Local BlockEntity blockEntity) {
        return original.call(frustum, box) && !Occlusion.isHidden((Occlusion.Tracked) blockEntity, anvil$reach(box, blockEntity).inflate(Occlusion.MARGIN));
    }

    /** The game's box is the block's collision shape; a dragon head's snout and an open lid are outside it. */
    @Unique
    private static AABB anvil$reach(AABB box, BlockEntity blockEntity) {
        AABB all = box.minmax(new AABB(blockEntity.getBlockPos()));
        return new AABB(all.minX - 0.25, all.minY, all.minZ - 0.25, all.maxX + 0.25, all.maxY + 0.25, all.maxZ + 0.25);
    }
}
