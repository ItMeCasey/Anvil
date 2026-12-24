package com.itmecasey.anvil.mixin.logic.path_types;

import com.itmecasey.anvil.logic.PathEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Shadow @Final private PathTypeCache pathTypesByPosCache;

    /** Called for every block change; sendBlockUpdated, which clears the game's cache, is not. */
    @Inject(method = "updatePOIOnBlockStateChange", at = @At("HEAD"))
    private void anvil$blockChanged(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        ((PathEffects.Cache) this.pathTypesByPosCache).anvil$changed(pos);
    }
}
