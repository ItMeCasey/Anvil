package com.itmecasey.anvil.mixin.memory.state_tables;

import com.itmecasey.anvil.memory.CompactState;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(StateHolder.class)
public abstract class StateHolderMixin implements CompactState {
    @Shadow @Final protected Object owner;
    @Shadow @Final private Comparable<?>[] propertyValues;
    @Shadow private Object[][] neighbors;

    @Unique private Object[] anvil$states;
    @Unique private int anvil$index;
    @Unique private int[] anvil$strides;

    @Override
    public void anvil$setTable(Object[] states, int index, int[] strides) {
        this.anvil$states = states;
        this.anvil$index = index;
        this.anvil$strides = strides;
    }

    /**
     * @author ItMeCasey
     * @reason multi-property states have no neighbor table; the neighbor is found by its position in the state list
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Overwrite
    private Object setValueInternal(Property property, int propertyIndex, Comparable value) {
        int valueIndex = property.getInternalIndex(value);
        if (valueIndex < 0) {
            throw new IllegalArgumentException("Cannot set property " + property + " to " + value + " on " + this.owner + ", it is not an allowed value");
        }
        if (this.anvil$states == null) {
            return this.neighbors[propertyIndex][valueIndex];
        }
        int current = property.getInternalIndex((Comparable) this.propertyValues[propertyIndex]);
        return this.anvil$states[this.anvil$index + (valueIndex - current) * this.anvil$strides[propertyIndex]];
    }
}
