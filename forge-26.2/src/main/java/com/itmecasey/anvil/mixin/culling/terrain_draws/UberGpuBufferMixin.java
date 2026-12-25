package com.itmecasey.anvil.mixin.culling.terrain_draws;

import com.itmecasey.anvil.culling.Placed;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The game's own table stays as it is; every change to it is told to the mesh as well. All of this happens under the game's copy lock. */
@Mixin(UberGpuBuffer.class)
public abstract class UberGpuBufferMixin {
    @Redirect(method = "getAllocation", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object anvil$get(Map<Object, Object> places, Object mesh) {
        return mesh instanceof Placed placed ? placed.anvil$place(this) : places.get(mesh);
    }

    @Redirect(method = "uploadStagedAllocations", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object anvil$put(Map<Object, Object> places, Object mesh, Object place) {
        if (mesh instanceof Placed placed) {
            placed.anvil$place(this, (TlsfAllocator.Allocation) place);
        }
        return places.put(mesh, place);
    }

    @Redirect(method = "freeAllocation", at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object anvil$remove(Map<Object, Object> places, Object mesh) {
        if (mesh instanceof Placed placed) {
            placed.anvil$place(this, null);
        }
        return places.remove(mesh);
    }

    @Redirect(method = "close", at = @At(value = "INVOKE", target = "Ljava/util/Map;clear()V"))
    private void anvil$clear(Map<Object, Object> places) {
        for (Object mesh : places.keySet()) {
            if (mesh instanceof Placed placed) {
                placed.anvil$place(this, null);
            }
        }
        places.clear();
    }
}
