package com.itmecasey.anvil.mixin.network.poi_saving;

import com.google.common.collect.ImmutableMap;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.storage.ChunkIOErrorReporter;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Points of interest are copied on the server thread and turned into NBT on a worker, the way the game already saves chunks. */
@Mixin(SectionStorage.class)
public abstract class SectionStorageMixin<R, P> {
    @Shadow @Final private static Logger LOGGER;
    @Shadow @Final private SimpleRegionStorage simpleRegionStorage;
    @Shadow @Final private Long2ObjectMap<Optional<R>> storage;
    @Shadow @Final private Codec<P> codec;
    @Shadow @Final private Function<R, P> packer;
    @Shadow @Final private HolderGetter.Provider registryAccess;
    @Shadow @Final private ChunkIOErrorReporter errorReporter;
    @Shadow @Final protected LevelHeightAccessor levelHeightAccessor;

    @Inject(method = "writeChunk(Lnet/minecraft/world/level/ChunkPos;)V", at = @At("HEAD"), cancellable = true)
    private void anvil$writeOnWorker(ChunkPos pos, CallbackInfo ci) {
        if (!((Object) this instanceof PoiManager)) {
            return; // Other storages may pack to something that is not a copy.
        }
        ci.cancel();
        Int2ObjectMap<P> packed = new Int2ObjectLinkedOpenHashMap<>();
        for (int y = this.levelHeightAccessor.getMinSectionY(); y <= this.levelHeightAccessor.getMaxSectionY(); y++) {
            Optional<R> section = this.storage.get(SectionPos.asLong(pos.x(), y, pos.z()));
            if (section != null && section.isPresent()) {
                packed.put(y, this.packer.apply(section.get()));
            }
        }
        RegistryOps<Tag> ops = this.registryAccess.createSerializationContext(NbtOps.INSTANCE);
        CompletableFuture<CompoundTag> encoded = CompletableFuture.supplyAsync(() -> {
            Map<Tag, Tag> sections = new HashMap<>();
            packed.int2ObjectEntrySet().forEach(entry -> this.codec.encodeStart(ops, entry.getValue()).resultOrPartial(LOGGER::error)
                    .ifPresent(tag -> sections.put(ops.createString(Integer.toString(entry.getIntKey())), tag)));
            return (CompoundTag) ops.createMap(ImmutableMap.of(
                    ops.createString("Sections"), ops.createMap(sections),
                    ops.createString("DataVersion"), ops.createInt(SharedConstants.getCurrentVersion().dataVersion().version())));
        }, Util.backgroundExecutor());
        this.simpleRegionStorage.write(pos, encoded::join).exceptionally(error -> {
            this.errorReporter.reportChunkSaveFailure(error, this.simpleRegionStorage.storageInfo(), pos);
            return null;
        });
    }
}
