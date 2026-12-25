package com.itmecasey.anvil.mixin.culling.terrain_draws;

import com.itmecasey.anvil.culling.Placed;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Unique private @Nullable Matrix4f anvil$view;
    @Unique private long anvil$now = -1;

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"))
    private void anvil$newFrame(Matrix4fc view, CallbackInfoReturnable<ChunkSectionsToRender> cir) {
        this.anvil$view = null;
        this.anvil$now = -1;
    }

    @WrapOperation(method = "prepareChunkRenders", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionMesh;getSectionDraw(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionMesh$SectionDraw;"))
    private SectionMesh.@Nullable SectionDraw anvil$draw(SectionMesh mesh, ChunkSectionLayer layer, Operation<SectionMesh.SectionDraw> original) {
        return mesh instanceof Placed placed ? placed.anvil$draw(layer) : original.call(mesh, layer);
    }

    /** The game looks up the place of every layer and then drops it when the section has nothing in that layer. */
    @WrapOperation(method = "prepareChunkRenders", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;getRenderSectionSlice(Lnet/minecraft/client/renderer/chunk/SectionMesh;Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSectionBufferSlice;"))
    private SectionRenderDispatcher.@Nullable RenderSectionBufferSlice anvil$onlyDrawn(SectionRenderDispatcher dispatcher, SectionMesh mesh, ChunkSectionLayer layer,
            Operation<SectionRenderDispatcher.RenderSectionBufferSlice> original) {
        if (!(mesh instanceof Placed placed)) {
            return mesh.getSectionDraw(layer) == null ? null : original.call(dispatcher, mesh, layer);
        }
        if (placed.anvil$draw(layer) == null) {
            return null;
        }
        SectionRenderDispatcher.RenderSectionBufferSlice slice = placed.anvil$slice(layer);
        if (slice == null) {
            slice = original.call(dispatcher, mesh, layer);
            placed.anvil$slice(layer, slice);
        }
        return slice;
    }

    /** Every section got its own copy of the same matrix, which is only read. */
    @WrapOperation(method = "prepareChunkRenders", at = @At(value = "NEW", target = "(Lorg/joml/Matrix4fc;)Lorg/joml/Matrix4f;"))
    private Matrix4f anvil$oneMatrix(Matrix4fc view, Operation<Matrix4f> original) {
        if (this.anvil$view == null) {
            this.anvil$view = original.call(view);
        }
        return this.anvil$view;
    }

    /** One clock reading per frame for fading in, not one per section. */
    @WrapOperation(method = "prepareChunkRenders", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMillis()J"))
    private long anvil$oneClock(Operation<Long> original) {
        if (this.anvil$now < 0) {
            this.anvil$now = original.call();
        }
        return this.anvil$now;
    }
}
