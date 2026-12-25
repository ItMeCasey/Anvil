package com.itmecasey.anvil.mixin.culling.quad_sorting;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.QuadOrder;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.unimi.dsi.fastutil.ints.IntArrays;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(VertexSorting.class)
public interface VertexSortingMixin {
    /**
     * @author ItMeCasey
     * @reason the same order without a comparator
     */
    @Overwrite
    static VertexSorting byDistance(VertexSorting.DistanceFunction function) {
        return values -> {
            Vector3f scratch = new Vector3f();
            int count = values.size();
            float[] keys = new float[count];
            for (int i = 0; i < count; i++) {
                keys[i] = function.apply(values.get(i, scratch));
            }
            if (DrawBatching.sorting) {
                return QuadOrder.farToNear(keys);
            }
            int[] indices = new int[count];
            for (int i = 0; i < count; i++) {
                indices[i] = i;
            }
            IntArrays.mergeSort(indices, (o1, o2) -> Float.compare(keys[o2], keys[o1]));
            return indices;
        };
    }
}
