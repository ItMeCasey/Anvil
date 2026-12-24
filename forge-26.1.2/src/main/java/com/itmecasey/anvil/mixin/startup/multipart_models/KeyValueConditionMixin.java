package com.itmecasey.anvil.mixin.startup.multipart_models;

import com.itmecasey.anvil.startup.AllTests;
import com.itmecasey.anvil.startup.PropertyTest;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.dispatch.multipart.KeyValueCondition;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps which property each condition looks at. The conditions themselves stay the game's own. */
@Mixin(KeyValueCondition.class)
public abstract class KeyValueConditionMixin {
    @ModifyReturnValue(method = "instantiate(Lnet/minecraft/world/level/block/state/StateDefinition;Ljava/lang/String;"
            + "Lnet/minecraft/client/renderer/block/dispatch/multipart/KeyValueCondition$Terms;)Ljava/util/function/Predicate;", at = @At("RETURN"))
    private static Predicate<?> anvil$noteProperty(Predicate<?> test, @Local(argsOnly = true) StateDefinition<?, ?> definition, @Local(argsOnly = true) String key) {
        return new PropertyTest<>(definition.getProperty(key), test);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @ModifyReturnValue(method = "instantiate(Lnet/minecraft/world/level/block/state/StateDefinition;)Ljava/util/function/Predicate;", at = @At("RETURN"))
    private Predicate<?> anvil$noteParts(Predicate<?> whole, @Local List<?> predicates) {
        List<PropertyTest<Object>> parts = new ArrayList<>(predicates.size());
        for (Object predicate : predicates) {
            if (!(predicate instanceof PropertyTest test)) {
                return whole;
            }
            parts.add(test);
        }
        return new AllTests<>(parts, (Predicate<Object>) whole);
    }
}
