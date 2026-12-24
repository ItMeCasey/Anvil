package com.itmecasey.anvil.mixin.culling.gui_batching;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.Shaders;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.gui.render.GuiRenderer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The vertex buffers are mapped once per frame instead of once per draw, and a texture that is already bound is not bound again. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Unique private final Map<GpuBuffer, GpuBuffer.MappedView> anvil$mapped = new IdentityHashMap<>();
    @Unique private final Object[] anvil$bound = new Object[6];
    @Unique private boolean anvil$shaders;

    @Inject(method = "recordDraws", at = @At("HEAD"))
    private void anvil$begin(CallbackInfo ci) {
        this.anvil$shaders = Shaders.active();
    }

    @WrapOperation(method = "recordDraws", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;mapBuffer(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;ZZ)Lcom/mojang/blaze3d/buffers/GpuBuffer$MappedView;"))
    private GpuBuffer.MappedView anvil$mapOnce(CommandEncoder encoder, GpuBufferSlice slice, boolean read, boolean write, Operation<GpuBuffer.MappedView> original) {
        if (!DrawBatching.gui || this.anvil$shaders) {
            return original.call(encoder, slice, read, write);
        }
        GpuBuffer.MappedView whole = this.anvil$mapped.computeIfAbsent(slice.buffer(), buffer -> original.call(encoder, buffer.slice(), read, write));
        ByteBuffer part = MemoryUtil.memSlice(whole.data(), (int) slice.offset(), (int) slice.length());
        return new GpuBuffer.MappedView() {
            @Override
            public ByteBuffer data() {
                return part;
            }

            @Override
            public void close() {
            }
        };
    }

    @Inject(method = "recordDraws", at = @At("RETURN"))
    private void anvil$unmap(CallbackInfo ci) {
        this.anvil$mapped.values().forEach(GpuBuffer.MappedView::close);
        this.anvil$mapped.clear();
    }

    @Inject(method = "executeDrawRange", at = @At("HEAD"))
    private void anvil$newPass(CallbackInfo ci) {
        Arrays.fill(this.anvil$bound, null);
    }

    @WrapWithCondition(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;bindTexture(Ljava/lang/String;Lcom/mojang/blaze3d/textures/GpuTextureView;Lcom/mojang/blaze3d/textures/GpuSampler;)V"))
    private boolean anvil$bindOnce(RenderPass pass, String name, GpuTextureView texture, GpuSampler sampler) {
        if (!DrawBatching.gui || this.anvil$shaders) {
            return true;
        }
        int slot = (name.charAt(name.length() - 1) - '0') * 2;
        if (this.anvil$bound[slot] == texture && this.anvil$bound[slot + 1] == sampler) {
            return false;
        }
        this.anvil$bound[slot] = texture;
        this.anvil$bound[slot + 1] = sampler;
        return true;
    }
}
