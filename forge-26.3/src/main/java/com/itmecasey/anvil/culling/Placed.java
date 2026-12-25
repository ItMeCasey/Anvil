package com.itmecasey.anvil.culling;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;

/** A section mesh that knows where in each of the big vertex buffers it lies, instead of being looked up for every layer of every frame. */
public interface Placed {
    TlsfAllocator.@Nullable Allocation anvil$place(Object buffer);

    /** A null place means it no longer lies there. */
    void anvil$place(Object buffer, TlsfAllocator.@Nullable Allocation place);

    /** What the mesh has in this layer, or null. */
    SectionMesh.@Nullable SectionDraw anvil$draw(ChunkSectionLayer layer);

    /** The finished answer of getRenderSectionSlice, or null when a place has changed since. */
    SectionRenderDispatcher.@Nullable RenderSectionBufferSlice anvil$slice(ChunkSectionLayer layer);

    void anvil$slice(ChunkSectionLayer layer, SectionRenderDispatcher.@Nullable RenderSectionBufferSlice slice);
}
