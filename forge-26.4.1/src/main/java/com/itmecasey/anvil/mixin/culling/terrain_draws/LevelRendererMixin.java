package com.itmecasey.anvil.mixin.culling.terrain_draws;

import com.itmecasey.anvil.culling.Placed;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @WrapOperation(method = "extractSectionDrawGroups", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionMesh;getSectionDraw(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionMesh$SectionDraw;"))
    private SectionMesh.@Nullable SectionDraw anvil$draw(SectionMesh mesh, ChunkSectionLayer layer, Operation<SectionMesh.SectionDraw> original) {
        return mesh instanceof Placed placed ? placed.anvil$draw(layer) : original.call(mesh, layer);
    }

    /** The game looks up the place of every layer and then drops it when the section has nothing in that layer. */
    @WrapOperation(method = "extractSectionDrawGroups", at = @At(value = "INVOKE",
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
}
