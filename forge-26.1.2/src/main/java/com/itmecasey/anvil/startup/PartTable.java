package com.itmecasey.anvil.startup;

import com.itmecasey.anvil.mixin.startup.multipart_models.StateHolderAccessor;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Which parts of a multipart model a state shows. For each value of each property the table holds the parts that value allows; the parts of a
 * state are those that all its values allow. Conditions that are not a plain list of properties (OR, other mods' own) are asked as before.
 */
public final class PartTable {
    private final Property<?>[] keys;
    private final long[][][] allowed;
    private final int[] asked;
    private final List<Predicate<BlockState>> conditions;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public PartTable(List<Predicate<BlockState>> conditions, BlockState any) {
        this.conditions = conditions;
        this.keys = ((StateHolderAccessor) any).anvil$keys();
        int words = (conditions.size() + 63) >> 6;
        this.allowed = new long[this.keys.length][][];
        for (int key = 0; key < this.keys.length; key++) {
            this.allowed[key] = new long[this.keys[key].getPossibleValues().size()][words];
            for (long[] parts : this.allowed[key]) {
                Arrays.fill(parts, -1L);
            }
        }
        int[] others = new int[conditions.size()];
        int count = 0;
        for (int part = 0; part < conditions.size(); part++) {
            if (!(conditions.get(part) instanceof AllTests<BlockState> all)) {
                others[count++] = part;
                continue;
            }
            for (PropertyTest<BlockState> one : all.parts()) {
                long[][] values = this.allowed[Arrays.asList(this.keys).indexOf(one.property())];
                Property property = one.property();
                for (Object value : property.getPossibleValues()) {
                    if (!one.test((BlockState) any.setValue(property, (Comparable) value))) {
                        values[property.getInternalIndex((Comparable) value)][part >> 6] &= ~(1L << part);
                    }
                }
            }
        }
        this.asked = Arrays.copyOf(others, count);
    }

    /** Null when the state is not of the block this table was made for. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public BitSet parts(BlockState state) {
        StateHolderAccessor holder = (StateHolderAccessor) state;
        if (holder.anvil$keys() != this.keys && !Arrays.equals(holder.anvil$keys(), this.keys)) {
            return null;
        }
        long[] parts = new long[(this.conditions.size() + 63) >> 6];
        Arrays.fill(parts, -1L);
        if ((this.conditions.size() & 63) != 0) {
            parts[parts.length - 1] = (1L << this.conditions.size()) - 1;
        }
        Comparable<?>[] values = holder.anvil$values();
        for (int key = 0; key < this.keys.length; key++) {
            long[] by = this.allowed[key][((Property) this.keys[key]).getInternalIndex((Comparable) values[key])];
            for (int word = 0; word < parts.length; word++) {
                parts[word] &= by[word];
            }
        }
        for (int part : this.asked) {
            if (!this.conditions.get(part).test(state)) {
                parts[part >> 6] &= ~(1L << part);
            }
        }
        return BitSet.valueOf(parts);
    }
}
