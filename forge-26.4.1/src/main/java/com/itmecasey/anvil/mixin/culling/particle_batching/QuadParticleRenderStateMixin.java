package com.itmecasey.anvil.mixin.culling.particle_batching;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.Shaders;
import com.itmecasey.anvil.culling.VertexWriter;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns each particle once instead of once per corner and writes its vertices straight to the buffer. */
@Mixin(QuadParticleRenderState.class)
public abstract class QuadParticleRenderStateMixin {
    @Unique private static final boolean ANVIL$LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

    @Unique private boolean anvil$shaders;

    @Inject(method = "buildLayer", at = @At("HEAD"))
    private void anvil$begin(SingleQuadParticle.Layer layer, VertexConsumer builder, CallbackInfo ci) {
        this.anvil$shaders = Shaders.active();
    }

    @Inject(method = "renderRotatedQuad", at = @At("HEAD"), cancellable = true)
    private void anvil$writeQuad(VertexConsumer builder, float x, float y, float z, float xRot, float yRot, float zRot, float wRot, float scale,
            float u0, float u1, float v0, float v1, int color, int light, CallbackInfo ci) {
        if (!DrawBatching.particles || this.anvil$shaders || !ANVIL$LITTLE_ENDIAN || !(builder instanceof BufferBuilder) || ((BufferBuilderAccessor) builder).anvil$format() != DefaultVertexFormat.PARTICLE) {
            return;
        }
        ci.cancel();
        BufferBuilderAccessor out = (BufferBuilderAccessor) builder;
        // The first two columns of the rotation matrix: the particle's right and up, scaled.
        float s = scale * 2 / (xRot * xRot + yRot * yRot + zRot * zRot + wRot * wRot);
        float rightX = scale - s * (yRot * yRot + zRot * zRot);
        float rightY = s * (xRot * yRot + zRot * wRot);
        float rightZ = s * (xRot * zRot - yRot * wRot);
        float upX = s * (xRot * yRot - zRot * wRot);
        float upY = scale - s * (xRot * xRot + zRot * zRot);
        float upZ = s * (yRot * zRot + xRot * wRot);
        int abgr = ARGB.toABGR(color);
        if (builder instanceof VertexWriter writer && writer.anvil$hasView()) { // culling.vertex_writing is on.
            int at = writer.anvil$reserve(4);
            ByteBuffer view = writer.anvil$view();
            anvil$vertex(view, at, x + rightX - upX, y + rightY - upY, z + rightZ - upZ, u1, v1, abgr, light);
            anvil$vertex(view, at + 28, x + rightX + upX, y + rightY + upY, z + rightZ + upZ, u1, v0, abgr, light);
            anvil$vertex(view, at + 56, x - rightX + upX, y - rightY + upY, z - rightZ + upZ, u0, v0, abgr, light);
            anvil$vertex(view, at + 84, x - rightX - upX, y - rightY - upY, z - rightZ - upZ, u0, v1, abgr, light);
            return;
        }
        anvil$vertex(out, x + rightX - upX, y + rightY - upY, z + rightZ - upZ, u1, v1, abgr, light);
        anvil$vertex(out, x + rightX + upX, y + rightY + upY, z + rightZ + upZ, u1, v0, abgr, light);
        anvil$vertex(out, x - rightX + upX, y - rightY + upY, z - rightZ + upZ, u0, v0, abgr, light);
        anvil$vertex(out, x - rightX - upX, y - rightY - upY, z - rightZ - upZ, u0, v1, abgr, light);
    }

    @Unique
    private static void anvil$vertex(ByteBuffer out, int at, float x, float y, float z, float u, float v, int abgr, int light) {
        out.putFloat(at, x);
        out.putFloat(at + 4, y);
        out.putFloat(at + 8, z);
        out.putFloat(at + 12, u);
        out.putFloat(at + 16, v);
        out.putInt(at + 20, abgr);
        out.putInt(at + 24, light);
    }

    /** DefaultVertexFormat.PARTICLE: position, texture, color, light. */
    @Unique
    private static void anvil$vertex(BufferBuilderAccessor out, float x, float y, float z, float u, float v, int abgr, int light) {
        long at = out.anvil$beginVertex();
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4, y);
        MemoryUtil.memPutFloat(at + 8, z);
        MemoryUtil.memPutFloat(at + 12, u);
        MemoryUtil.memPutFloat(at + 16, v);
        MemoryUtil.memPutInt(at + 20, abgr);
        MemoryUtil.memPutInt(at + 24, light);
    }
}
