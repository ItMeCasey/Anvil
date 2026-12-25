package com.itmecasey.anvil.startup;

import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;

/** The models one baker made for a multipart block, by the parts they show. */
public record BakedParts(WeakReference<ModelBaker> baker, ConcurrentMap<BitSet, BlockStateModel> models) {
}
