package com.itmecasey.anvil.mixin.logic.light_storage;

import com.itmecasey.anvil.logic.LightParts;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The game's own map stays empty, so its copy costs nothing. */
@Mixin(DataLayerStorageMap.class)
public abstract class DataLayerStorageMapMixin implements LightParts.Holder {
    @Unique private LightParts anvil$parts = new LightParts();

    @Override
    public LightParts anvil$parts() {
        return this.anvil$parts;
    }

    @Override
    public void anvil$use(LightParts parts) {
        this.anvil$parts = parts;
    }

    @Redirect(method = {"copyDataLayer", "getLayer"}, at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;get(J)Ljava/lang/Object;", remap = false))
    private Object anvil$get(Long2ObjectOpenHashMap<DataLayer> map, long section) {
        return this.anvil$parts.get(section);
    }

    @Redirect(method = "hasLayer", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;containsKey(J)Z", remap = false))
    private boolean anvil$has(Long2ObjectOpenHashMap<DataLayer> map, long section) {
        return this.anvil$parts.get(section) != null;
    }

    @Redirect(method = {"copyDataLayer", "setLayer"}, at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;put(JLjava/lang/Object;)Ljava/lang/Object;", remap = false))
    private Object anvil$put(Long2ObjectOpenHashMap<DataLayer> map, long section, Object layer) {
        return this.anvil$parts.put(section, (DataLayer) layer);
    }

    @Redirect(method = "removeLayer", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;remove(J)Ljava/lang/Object;", remap = false))
    private Object anvil$remove(Long2ObjectOpenHashMap<DataLayer> map, long section) {
        return this.anvil$parts.remove(section);
    }
}
