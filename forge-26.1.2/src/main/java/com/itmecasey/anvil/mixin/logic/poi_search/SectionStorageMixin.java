package com.itmecasey.anvil.mixin.logic.poi_search;

import com.itmecasey.anvil.logic.PoiChunks;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The only two places where a section can appear. */
@Mixin(SectionStorage.class)
public abstract class SectionStorageMixin {
    @Inject(method = "getOrCreate", at = @At("RETURN"))
    private void anvil$created(long sectionPos, CallbackInfoReturnable<Object> cir) {
        if (this instanceof PoiChunks chunks) {
            chunks.anvil$forget(ChunkPos.pack(SectionPos.x(sectionPos), SectionPos.z(sectionPos)));
        }
    }

    @Inject(method = "unpackChunk(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/storage/SectionStorage$PackedChunk;)V", at = @At("RETURN"))
    private void anvil$unpacked(ChunkPos pos, @Coerce Object packed, CallbackInfo ci) {
        if (this instanceof PoiChunks chunks) {
            chunks.anvil$forget(pos.pack());
        }
    }
}
