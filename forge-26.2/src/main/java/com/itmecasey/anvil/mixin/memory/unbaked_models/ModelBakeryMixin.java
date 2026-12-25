package com.itmecasey.anvil.mixin.memory.unbaked_models;

import com.itmecasey.anvil.memory.LoadedModels;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge keeps the bakery after a resource load; what it was made from is only needed to bake again, which the game does with a new bakery. */
@Mixin(ModelBakery.class)
public abstract class ModelBakeryMixin implements LoadedModels {
    @Shadow @Final @Mutable private Map<BlockState, BlockStateModel.UnbakedRoot> unbakedBlockStateModels;
    @Shadow @Final @Mutable private Map<Identifier, ClientItem> clientInfos;
    @Shadow @Final @Mutable private Map<Identifier, ResolvedModel> resolvedModels;

    @Override
    public void anvil$drop() {
        this.unbakedBlockStateModels = null;
        this.clientInfos = null;
        this.resolvedModels = null;
    }

    @Inject(method = "bakeModels", at = @At("HEAD"))
    private void anvil$explain(CallbackInfoReturnable<CompletableFuture<ModelBakery.BakingResult>> cir) {
        if (this.unbakedBlockStateModels == null) {
            throw new IllegalStateException("This model bakery is finished. A mod that bakes with it again needs memory.unbaked_models=false in config/anvil-common.toml");
        }
    }
}
