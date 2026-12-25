package com.itmecasey.anvil.mixin.culling.biome_colors;

import com.itmecasey.anvil.culling.BiomeCache;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin implements BiomeCache.Stamped {
    @Unique private volatile int anvil$stamp = BiomeCache.newStamp();

    @Override
    public int anvil$stamp() {
        return this.anvil$stamp;
    }

    @WrapOperation(method = "calculateBlockTint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> anvil$remember(ClientLevel level, BlockPos pos, Operation<Holder<Biome>> original) {
        return BiomeCache.get(this.anvil$stamp, pos, at -> original.call(level, at));
    }

    /** Where the game drops its blended colors, and when a chunk goes. */
    @Inject(method = {"onChunkLoaded", "clearTintCaches", "unload"}, at = @At("HEAD"))
    private void anvil$forget(CallbackInfo ci) {
        this.anvil$stamp = BiomeCache.newStamp();
    }
}
