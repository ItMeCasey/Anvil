package com.itmecasey.anvil.mixin.memory.state_tables;

import com.google.common.collect.ImmutableList;
import com.itmecasey.anvil.memory.CompactState;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StateDefinition.class)
public abstract class StateDefinitionMixin {
    @Redirect(method = "createMultiPropertyStates", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private static void anvil$skipNeighborTables(Map<?, ?> states, BiConsumer<?, ?> fill) {
    }

    @Inject(method = "createMultiPropertyStates", at = @At("RETURN"))
    private static void anvil$shareStateList(CallbackInfoReturnable<ImmutableList<?>> cir) {
        Object[] states = cir.getReturnValue().toArray();
        Property<?>[] keys = ((StateHolder<?, ?>) states[0]).getProperties().toArray(new Property<?>[0]);
        // The list is a cartesian product: the last property changes fastest.
        int[] strides = new int[keys.length];
        int stride = 1;
        for (int i = keys.length - 1; i >= 0; i--) {
            strides[i] = stride;
            stride *= keys[i].getPossibleValues().size();
        }
        for (int i = 0; i < states.length; i++) {
            ((CompactState) states[i]).anvil$setTable(states, i, strides);
        }
    }
}
