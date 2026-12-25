package com.itmecasey.anvil.mixin.startup.multipart_models;

import com.itmecasey.anvil.startup.AllTests;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.dispatch.multipart.Condition;
import net.minecraft.client.renderer.block.dispatch.multipart.Selector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Selector.class)
public abstract class SelectorMixin {
    @Shadow @Final private Optional<Condition> condition;

    /** A part without a condition is always shown. */
    @SuppressWarnings("unchecked")
    @ModifyReturnValue(method = "instantiate", at = @At("RETURN"))
    private Predicate<?> anvil$always(Predicate<?> test) {
        return this.condition.isEmpty() ? new AllTests<>(List.of(), (Predicate<Object>) test) : test;
    }
}
