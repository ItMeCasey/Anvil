package com.itmecasey.anvil.mixin.culling.vertex_writing;

import com.itmecasey.anvil.culling.VertexMemory;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.nio.ByteBuffer;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ByteBufferBuilder.class)
public abstract class ByteBufferBuilderMixin implements VertexMemory {
    @Shadow private long pointer;
    @Shadow private long capacity;
    @Unique private @Nullable ByteBuffer anvil$memory;

    @Inject(method = {"<init>(IJ)V", "resize", "close"}, at = @At("TAIL"))
    private void anvil$look(CallbackInfo ci) {
        this.anvil$memory = this.pointer != 0L && this.capacity <= Integer.MAX_VALUE ? MemoryUtil.memByteBuffer(this.pointer, (int) this.capacity) : null;
    }

    @Override
    public @Nullable ByteBuffer anvil$memory() {
        return this.anvil$memory;
    }

    @Override
    public long anvil$start() {
        return this.pointer;
    }
}
