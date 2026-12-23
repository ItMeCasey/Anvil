package com.itmecasey.anvil.mixin.network.compression;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.CompressionDecoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Packets too small to be compressed are passed on without a copy. Compressed ones already use pooled memory in vanilla. */
@Mixin(CompressionDecoder.class)
public abstract class CompressionDecoderMixin {
    @WrapOperation(method = "decode", at = @At(value = "INVOKE", target = "Lio/netty/buffer/ByteBuf;readBytes(I)Lio/netty/buffer/ByteBuf;"))
    private ByteBuf anvil$shareSmallPacket(ByteBuf in, int length, Operation<ByteBuf> original) {
        return in.readRetainedSlice(length);
    }
}
