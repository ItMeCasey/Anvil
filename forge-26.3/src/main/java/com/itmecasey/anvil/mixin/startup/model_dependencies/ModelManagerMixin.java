package com.itmecasey.anvil.mixin.startup.model_dependencies;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelManager.class)
public abstract class ModelManagerMixin {
    /** The list holds one entry per block state, but the states of a block mostly share one model: ask each model once. */
    @WrapOperation(method = "discoverModelDependencies", at = @At(value = "INVOKE", target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V", ordinal = 0))
    private static void anvil$eachModelOnce(Collection<Object> models, Consumer<Object> addRoot, Operation<Void> original) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        original.call(models, (Consumer<Object>) model -> {
            if (seen.add(model)) {
                addRoot.accept(model);
            }
        });
    }
}
