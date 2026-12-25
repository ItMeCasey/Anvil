package com.itmecasey.anvil.mixin.culling.gui_batching;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.Shaders;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Arrays;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A texture that is already bound is not bound again. This version of the game maps its vertex buffer once per frame by itself. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Unique private final Object[] anvil$bound = new Object[6];
    @Unique private boolean anvil$shaders;

    @Inject(method = "executeDrawRange", at = @At("HEAD"))
    private void anvil$newPass(CallbackInfo ci) {
        Arrays.fill(this.anvil$bound, null);
        this.anvil$shaders = Shaders.active();
    }

    @WrapWithCondition(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;)V"))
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
