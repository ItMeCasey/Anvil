package com.itmecasey.anvil.mixin.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import java.util.zip.Deflater;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Compresses straight from one pooled network buffer into another; vanilla copies every packet through a new array. */
@Mixin(CompressionEncoder.class)
public abstract class CompressionEncoderMixin extends MessageToByteEncoder<ByteBuf> {
    @Shadow @Final private Deflater deflater;
    @Shadow private int threshold;

    /** Starts with a likely size, so the pooled buffer rarely has to grow and copy. */
    @Override
    protected ByteBuf allocateBuffer(ChannelHandlerContext ctx, ByteBuf packet, boolean preferDirect) {
        int length = packet.readableBytes();
        return ctx.alloc().ioBuffer(length < this.threshold ? length + 1 : Math.max(256, length / 2));
    }

    @Inject(method = "encode(Lio/netty/channel/ChannelHandlerContext;Lio/netty/buffer/ByteBuf;Lio/netty/buffer/ByteBuf;)V", at = @At("HEAD"), cancellable = true)
    private void anvil$compress(ChannelHandlerContext ctx, ByteBuf packet, ByteBuf out, CallbackInfo ci) {
        int length = packet.readableBytes();
        // Small packets are not compressed; oversized ones keep vanilla's error.
        if (length < this.threshold || length > 8388608 || packet.nioBufferCount() != 1 || out.nioBufferCount() != 1) {
            return;
        }
        ci.cancel();
        VarInt.write(out, length);
        try {
            this.deflater.setInput(packet.nioBuffer());
            this.deflater.finish();
            while (!this.deflater.finished()) {
                out.ensureWritable(1024);
                int written = this.deflater.deflate(out.internalNioBuffer(out.writerIndex(), out.writableBytes()));
                out.writerIndex(out.writerIndex() + written);
            }
        } finally {
            this.deflater.reset(); // Also lets go of the packet's memory before it returns to the pool.
        }
        packet.skipBytes(length);
    }
}
