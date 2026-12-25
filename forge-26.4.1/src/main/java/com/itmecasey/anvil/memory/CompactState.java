package com.itmecasey.anvil.memory;

/** A state that finds its neighbors by arithmetic in its block's state list instead of holding its own tables. */
public interface CompactState {
    void anvil$setTable(Object[] states, int index, int[] strides);
}
