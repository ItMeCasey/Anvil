package com.itmecasey.anvil.mixin.memory.face_cache;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Equal "which faces are sturdy" arrays are shared; the game never writes to them after building them. */
@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache")
public abstract class FaceCacheMixin {
    @Unique private static final ConcurrentMap<Long, boolean[]> anvil$faces = new ConcurrentHashMap<>();

    @Shadow @Final @Mutable private boolean[] faceSturdy;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void anvil$shareFaces(CallbackInfo ci) {
        long key = 0;
        for (int i = 0; i < this.faceSturdy.length; i++) {
            if (this.faceSturdy[i]) {
                key |= 1L << i;
            }
        }
        boolean[] shared = anvil$faces.putIfAbsent(key, this.faceSturdy);
        if (shared != null) {
            this.faceSturdy = shared;
        }
    }
}
