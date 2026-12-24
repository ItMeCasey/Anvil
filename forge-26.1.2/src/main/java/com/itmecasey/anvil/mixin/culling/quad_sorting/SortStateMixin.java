package com.itmecasey.anvil.mixin.culling.quad_sorting;

import com.itmecasey.anvil.culling.DrawBatching;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MeshData.SortState.class)
public abstract class SortStateMixin {
    @Shadow @Final private CompactVectorArray centroids;
    @Shadow @Final private VertexFormat.IndexType indexType;

    /** Two triangles per quad, written quad by quad instead of number by number. */
    @Inject(method = "buildSortedIndexBuffer", at = @At("HEAD"), cancellable = true)
    private void anvil$writeQuads(ByteBufferBuilder target, VertexSorting sorting, CallbackInfoReturnable<ByteBufferBuilder.Result> cir) {
        if (!DrawBatching.sorting) {
            return;
        }
        int[] order = sorting.sort(this.centroids);
        int size = order.length * 6 * this.indexType.bytes;
        ByteBuffer out = MemoryUtil.memByteBuffer(target.reserve(size), size);
        int at = 0;
        if (this.indexType == VertexFormat.IndexType.SHORT) {
            for (int quad : order) {
                int first = quad * 4;
                out.putShort(at, (short) first);
                out.putShort(at + 2, (short) (first + 1));
                out.putShort(at + 4, (short) (first + 2));
                out.putShort(at + 6, (short) (first + 2));
                out.putShort(at + 8, (short) (first + 3));
                out.putShort(at + 10, (short) first);
                at += 12;
            }
        } else {
            for (int quad : order) {
                int first = quad * 4;
                out.putInt(at, first);
                out.putInt(at + 4, first + 1);
                out.putInt(at + 8, first + 2);
                out.putInt(at + 12, first + 2);
                out.putInt(at + 16, first + 3);
                out.putInt(at + 20, first);
                at += 24;
            }
        }
        cir.setReturnValue(target.build());
    }
}
