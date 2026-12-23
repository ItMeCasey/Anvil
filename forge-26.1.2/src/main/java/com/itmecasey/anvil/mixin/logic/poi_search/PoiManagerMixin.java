package com.itmecasey.anvil.mixin.logic.poi_search;

import com.itmecasey.anvil.logic.PoiChunks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiSection;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Villagers search 81 chunks of 24 sections, nearly all empty; this remembers the sections that exist. Results and order stay the same. */
@Mixin(PoiManager.class)
public abstract class PoiManagerMixin extends SectionStorage<PoiSection, PoiSection.Packed> implements PoiChunks {
    @Unique private static final PoiSection[] ANVIL$NONE = new PoiSection[0];

    @Unique private final Long2ObjectOpenHashMap<PoiSection[]> anvil$chunks = new Long2ObjectOpenHashMap<>();

    private PoiManagerMixin() {
        super(null, null, null, null, null, null, null, null);
    }

    @Override
    public void anvil$forget(long chunkKey) {
        this.anvil$chunks.remove(chunkKey);
    }

    @Unique
    private PoiSection[] anvil$sections(ChunkPos pos) {
        PoiSection[] known = this.anvil$chunks.get(pos.pack());
        if (known != null) {
            return known;
        }
        List<PoiSection> found = new ArrayList<>();
        for (int y = this.levelHeightAccessor.getMinSectionY(); y <= this.levelHeightAccessor.getMaxSectionY(); y++) {
            this.getOrLoad(SectionPos.asLong(pos.x(), y, pos.z())).ifPresent(found::add);
        }
        known = found.isEmpty() ? ANVIL$NONE : found.toArray(ANVIL$NONE);
        this.anvil$chunks.put(pos.pack(), known);
        return known;
    }

    @Inject(method = "getInChunk", at = @At("HEAD"), cancellable = true)
    private void anvil$inChunk(Predicate<Holder<PoiType>> predicate, ChunkPos pos, PoiManager.Occupancy occupancy, CallbackInfoReturnable<Stream<PoiRecord>> cir) {
        PoiSection[] sections = this.anvil$sections(pos);
        cir.setReturnValue(sections.length == 0 ? Stream.empty()
                : sections.length == 1 ? sections[0].getRecords(predicate, occupancy)
                : Arrays.stream(sections).flatMap(section -> section.getRecords(predicate, occupancy)));
    }

    @Inject(method = "getInSquare", at = @At("HEAD"), cancellable = true)
    private void anvil$inSquare(Predicate<Holder<PoiType>> predicate, BlockPos center, int radius, PoiManager.Occupancy occupancy, CallbackInfoReturnable<Stream<PoiRecord>> cir) {
        int reach = Math.floorDiv(radius, 16) + 1;
        ChunkPos middle = ChunkPos.containing(center);
        List<PoiSection> sections = null;
        for (int z = middle.z() - reach; z <= middle.z() + reach; z++) {
            for (int x = middle.x() - reach; x <= middle.x() + reach; x++) {
                PoiSection[] known = this.anvil$chunks.get(ChunkPos.pack(x, z));
                if (known == null) {
                    return; // Vanilla reads chunks from disk only when the search gets that far.
                }
                if (known.length > 0) {
                    if (sections == null) {
                        sections = new ArrayList<>();
                    }
                    Collections.addAll(sections, known);
                }
            }
        }
        cir.setReturnValue(sections == null ? Stream.empty() : sections.stream().flatMap(section -> section.getRecords(predicate, occupancy)).filter(record -> {
            BlockPos pos = record.getPos();
            return Math.abs(pos.getX() - center.getX()) <= radius && Math.abs(pos.getZ() - center.getZ()) <= radius;
        }));
    }
}
