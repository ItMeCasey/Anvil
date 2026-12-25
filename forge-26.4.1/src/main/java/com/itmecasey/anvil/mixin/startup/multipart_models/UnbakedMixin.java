package com.itmecasey.anvil.mixin.startup.multipart_models;

import com.itmecasey.anvil.startup.BakedParts;
import com.itmecasey.anvil.startup.PartTable;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** States that show the same parts look the same: they get the same group and the same baked model. */
@Mixin(MultiPartModel.Unbaked.class)
public abstract class UnbakedMixin {
    @Shadow @Final private List<MultiPartModel.Selector<BlockStateModel.Unbaked>> selectors;

    @Unique private final ConcurrentMap<BitSet, Object> anvil$groups = new ConcurrentHashMap<>();
    @Unique private volatile PartTable anvil$table;
    @Unique private volatile BakedParts anvil$baked;

    @Unique
    private BitSet anvil$parts(BlockState state) {
        PartTable table = this.anvil$table;
        if (table == null) {
            table = new PartTable(this.selectors.stream().map(MultiPartModel.Selector::condition).toList(), state);
            this.anvil$table = table;
        }
        return table.parts(state);
    }

    /** A model is baked once per resource load; another baker must not get models made by the last one. */
    @Unique
    private ConcurrentMap<BitSet, BlockStateModel> anvil$modelsOf(ModelBaker baker) {
        BakedParts baked = this.anvil$baked;
        if (baked == null || baked.baker().get() != baker) {
            synchronized (this) {
                baked = this.anvil$baked;
                if (baked == null || baked.baker().get() != baker) {
                    baked = new BakedParts(new WeakReference<>(baker), new ConcurrentHashMap<>());
                    this.anvil$baked = baked;
                }
            }
        }
        return baked.models();
    }

    @WrapMethod(method = "visualEqualityGroup")
    private Object anvil$group(BlockState state, Operation<Object> original) {
        BitSet parts = this.anvil$parts(state);
        return parts == null ? original.call(state) : this.anvil$groups.computeIfAbsent(parts, key -> new Object());
    }

    @WrapMethod(method = "bake")
    private BlockStateModel anvil$bake(BlockState state, ModelBaker baker, Operation<BlockStateModel> original) {
        BitSet parts = this.anvil$parts(state);
        if (parts == null) {
            return original.call(state, baker);
        }
        ConcurrentMap<BitSet, BlockStateModel> models = this.anvil$modelsOf(baker);
        BlockStateModel model = models.get(parts);
        if (model == null) {
            model = original.call(state, baker);
            BlockStateModel first = models.putIfAbsent(parts, model);
            model = first == null ? model : first;
        }
        return model;
    }
}
