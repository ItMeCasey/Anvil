package com.itmecasey.anvil.mixin.culling.vertex_writing;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.Shaders;
import com.itmecasey.anvil.culling.VertexMemory;
import com.itmecasey.anvil.culling.VertexWriter;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's own code writes the same numbers to the same places; only the way into memory is shorter. */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements VertexWriter {
    @Shadow @Final private static boolean IS_LITTLE_ENDIAN;
    @Shadow @Final private ByteBufferBuilder buffer;
    @Shadow @Final private int vertexSize;
    @Shadow private long vertexPointer;
    @Shadow private int vertices;
    /** Null: write the game's way. */
    @Unique private @Nullable ByteBuffer anvil$view;
    @Unique private long anvil$start;
    @Unique private boolean anvil$boxes;

    @Shadow
    protected abstract void ensureBuilding();

    @Shadow
    protected abstract void endLastVertex();

    @Shadow
    private static void putRgba(long pointer, int argb) {
        throw new AssertionError();
    }

    @Shadow
    private static void putPackedUv(long pointer, int packedUv) {
        throw new AssertionError();
    }

    @Shadow
    private static void putVec3f(long pointer, float x, float y, float z) {
        throw new AssertionError();
    }

    @Shadow
    private static void putNormals(long pointer, float x, float y, float z) {
        throw new AssertionError();
    }

    @Shadow
    private static byte normalIntValue(float c) {
        throw new AssertionError();
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void anvil$look(ByteBufferBuilder buffer, PrimitiveTopology mode, VertexFormat format, CallbackInfo ci) {
        this.anvil$boxes = format == DefaultVertexFormat.ENTITY && mode == PrimitiveTopology.QUADS && this.vertexSize == 36 && IS_LITTLE_ENDIAN && !Shaders.active();
    }

    /** The memory can have moved to make room. */
    @Redirect(method = "beginVertex", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;reserve(I)J"))
    private long anvil$follow(ByteBufferBuilder buffer, int size) {
        long pointer = buffer.reserve(size);
        this.anvil$follow();
        return pointer;
    }

    @Unique
    private void anvil$follow() {
        VertexMemory memory = (VertexMemory) this.buffer;
        ByteBuffer view = DrawBatching.vertices && IS_LITTLE_ENDIAN ? memory.anvil$memory() : null;
        if (view != this.anvil$view) {
            this.anvil$view = view;
        }
        this.anvil$start = memory.anvil$start();
    }

    @Redirect(method = {"setUv", "setUv3", "setLineWidth", "addVertex(FFFIFFIIFFF)V"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memPutFloat(JF)V", remap = false))
    private void anvil$float(long pointer, float value) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            view.putFloat((int) (pointer - this.anvil$start), value);
        } else {
            MemoryUtil.memPutFloat(pointer, value);
        }
    }

    @Redirect(method = {"addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", "addVertex(FFFIFFIIFFF)V"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putVec3f(JFFF)V"))
    private void anvil$position(long pointer, float x, float y, float z) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            int at = (int) (pointer - this.anvil$start);
            view.putFloat(at, x);
            view.putFloat(at + 4, y);
            view.putFloat(at + 8, z);
        } else {
            putVec3f(pointer, x, y, z);
        }
    }

    @Redirect(method = {"setNormal(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", "addVertex(FFFIFFIIFFF)V"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putNormals(JFFF)V"))
    private void anvil$normal(long pointer, float x, float y, float z) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            int at = (int) (pointer - this.anvil$start);
            view.put(at, normalIntValue(x));
            view.put(at + 1, normalIntValue(y));
            view.put(at + 2, normalIntValue(z));
        } else {
            putNormals(pointer, x, y, z);
        }
    }

    @Redirect(method = "setColor(IIII)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memPutByte(JB)V", remap = false))
    private void anvil$byte(long pointer, byte value) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            view.put((int) (pointer - this.anvil$start), value);
        } else {
            MemoryUtil.memPutByte(pointer, value);
        }
    }

    @Redirect(method = "uvShort", at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memPutShort(JS)V", remap = false))
    private void anvil$short(long pointer, short value) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            view.putShort((int) (pointer - this.anvil$start), value);
        } else {
            MemoryUtil.memPutShort(pointer, value);
        }
    }

    @Redirect(method = {"setColor(I)Lcom/mojang/blaze3d/vertex/VertexConsumer;", "addVertex(FFFIFFIIFFF)V"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putRgba(JI)V"))
    private void anvil$rgba(long pointer, int argb) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            view.putInt((int) (pointer - this.anvil$start), ARGB.toABGR(argb));
        } else {
            putRgba(pointer, argb);
        }
    }

    @Redirect(method = {"setOverlay", "setLight", "addVertex(FFFIFFIIFFF)V"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putPackedUv(JI)V"))
    private void anvil$packedUv(long pointer, int packedUv) {
        ByteBuffer view = this.anvil$view;
        if (view != null) {
            view.putInt((int) (pointer - this.anvil$start), packedUv);
        } else {
            putPackedUv(pointer, packedUv);
        }
    }

    @Override
    public boolean anvil$hasView() {
        return DrawBatching.vertices && IS_LITTLE_ENDIAN && ((VertexMemory) this.buffer).anvil$memory() != null;
    }

    @Override
    public boolean anvil$takesBoxes() {
        return this.anvil$boxes && this.anvil$hasView();
    }

    @Override
    public int anvil$reserve(int count) {
        this.ensureBuilding();
        this.endLastVertex();
        if (this.vertices + count > 16777215) {
            throw new IllegalStateException("Trying to write too many vertices (>16777215) into BufferBuilder");
        }
        this.vertices += count;
        long pointer = this.buffer.reserve(this.vertexSize * count);
        this.vertexPointer = pointer + (long) this.vertexSize * (count - 1);
        this.anvil$follow();
        return (int) (pointer - this.anvil$start);
    }

    /** Only after reserve: making room can also have made the memory too large for a view. */
    @Override
    public ByteBuffer anvil$view() {
        ByteBuffer view = this.anvil$view;
        if (view == null) {
            throw new IllegalStateException("More than 2 GB of vertices in one buffer; turn off culling.vertex_writing in config/anvil-common.toml");
        }
        return view;
    }
}
