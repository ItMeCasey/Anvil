package com.itmecasey.anvil.mixin.logic.light_spread;

import com.itmecasey.anvil.logic.LightSpread;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LayerLightSectionStorage.class)
public abstract class LayerLightSectionStorageMixin<M extends DataLayerStorageMap<M>> implements LightSpread.Storage {
    @Shadow @Final protected M updatingSectionData;
    @Shadow @Final protected LongSet changedSections;
    @Shadow @Final protected LongSet sectionsAffectedByLightUpdates;

    @Shadow protected abstract boolean lightOnInSection(long sectionNode);

    @Override
    public @Nullable DataLayer anvil$layer(long section) {
        return this.updatingSectionData.getLayer(section);
    }

    @Override
    public DataLayer anvil$changed(long section) {
        return this.changedSections.add(section) ? this.updatingSectionData.copyDataLayer(section) : this.updatingSectionData.getLayer(section);
    }

    @Override
    public LongSet anvil$touched() {
        return this.sectionsAffectedByLightUpdates;
    }

    @Override
    public boolean anvil$lightOn(long section) {
        return this.lightOnInSection(section);
    }

    @Override
    public int anvil$bottom() {
        return Integer.MAX_VALUE;
    }
}
