package com.itmecasey.anvil.mixin.culling.terrain_draws;

import com.itmecasey.anvil.culling.Placed;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
public abstract class CompiledSectionMeshMixin implements Placed {
    @Unique private static final int ANVIL$LAYERS = ChunkSectionLayer.values().length;

    @Shadow @Final private Map<ChunkSectionLayer, SectionMesh.SectionDraw> draws;

    /** For every layer what is drawn, then for every layer where it lies: all a frame asks for, in one piece of memory. */
    @Unique private final Object[] anvil$ready = new Object[ANVIL$LAYERS * 2];
    /** One for each layer and one for the sorted indices of the translucent one; most meshes lie in one or two. */
    @Unique private Object[] anvil$buffers = new Object[2];
    @Unique private TlsfAllocator.Allocation[] anvil$places = new TlsfAllocator.Allocation[2];

    @Inject(method = "<init>", at = @At("RETURN"))
    private void anvil$made(CallbackInfo ci) {
        this.draws.forEach((layer, draw) -> this.anvil$ready[layer.ordinal()] = draw);
    }

    @Inject(method = "close", at = @At("RETURN"))
    private void anvil$closed(CallbackInfo ci) {
        Arrays.fill(this.anvil$ready, null);
    }

    @Override
    public SectionMesh.@Nullable SectionDraw anvil$draw(ChunkSectionLayer layer) {
        return (SectionMesh.SectionDraw) this.anvil$ready[layer.ordinal()];
    }

    @Override
    public SectionRenderDispatcher.@Nullable RenderSectionBufferSlice anvil$slice(ChunkSectionLayer layer) {
        return (SectionRenderDispatcher.RenderSectionBufferSlice) this.anvil$ready[ANVIL$LAYERS + layer.ordinal()];
    }

    @Override
    public void anvil$slice(ChunkSectionLayer layer, SectionRenderDispatcher.@Nullable RenderSectionBufferSlice slice) {
        this.anvil$ready[ANVIL$LAYERS + layer.ordinal()] = slice;
    }

    @Override
    public TlsfAllocator.@Nullable Allocation anvil$place(Object buffer) {
        Object[] buffers = this.anvil$buffers;
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] == buffer) {
                return this.anvil$places[i];
            }
        }
        return null;
    }

    @Override
    public void anvil$place(Object buffer, TlsfAllocator.@Nullable Allocation place) {
        Arrays.fill(this.anvil$ready, ANVIL$LAYERS, ANVIL$LAYERS * 2, null);
        int free = -1;
        for (int i = 0; i < this.anvil$buffers.length; i++) {
            if (this.anvil$buffers[i] == buffer) {
                this.anvil$places[i] = place;
                if (place == null) {
                    this.anvil$buffers[i] = null;
                }
                return;
            }
            if (free < 0 && this.anvil$buffers[i] == null) {
                free = i;
            }
        }
        if (place != null) {
            if (free < 0) {
                free = this.anvil$buffers.length;
                this.anvil$buffers = Arrays.copyOf(this.anvil$buffers, free + 2);
                this.anvil$places = Arrays.copyOf(this.anvil$places, free + 2);
            }
            this.anvil$buffers[free] = buffer;
            this.anvil$places[free] = place;
        }
    }
}
