package com.itmecasey.anvil.logic;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.Arrays;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import org.jspecify.annotations.Nullable;

/** Light data by chunk column. A copy shares everything; after it, only the columns that change are copied. */
public final class LightParts {
    private static final long COLUMN = ~0xFFFFFL;

    /** Open addressing; 0 is a free slot. A column that lost its data keeps its slot until the table is built again. */
    private long[] keys;
    private DataLayer[] @Nullable [] columns;
    private int used;
    /** The section at index 0 of every column. */
    private int low;
    private boolean ownTable = true;
    private boolean[] ownColumn;

    public LightParts() {
        this.keys = new long[16];
        this.columns = new DataLayer[16][];
        this.ownColumn = new boolean[16];
        this.low = Integer.MAX_VALUE;
    }

    private LightParts(LightParts other) {
        this.keys = other.keys;
        this.columns = other.columns;
        this.used = other.used;
        this.low = other.low;
        this.ownTable = false;
        this.ownColumn = new boolean[other.keys.length];
    }

    /** On the game's map of light data. */
    public interface Holder {
        LightParts anvil$parts();

        void anvil$use(LightParts parts);
    }

    /** On the game's sky light data. */
    public interface Tops {
        void anvil$topsChange();
    }

    public LightParts copy() {
        ownTable = false;
        Arrays.fill(ownColumn, false);
        return new LightParts(this);
    }

    /** The column's slot, or the free slot where it would go. */
    private static int slot(long[] keys, long key) {
        int slot = (int) HashCommon.mix(key) & keys.length - 1;
        while (keys[slot] != 0 && keys[slot] != key) {
            slot = slot + 1 & keys.length - 1;
        }
        return slot;
    }

    public @Nullable DataLayer get(long section) {
        DataLayer[] column = columns[slot(keys, section & COLUMN | 1)];
        if (column == null) {
            return null;
        }
        int index = SectionPos.y(section) - low;
        return index >= 0 && index < column.length ? column[index] : null;
    }

    public @Nullable DataLayer put(long section, @Nullable DataLayer layer) {
        int y = SectionPos.y(section);
        long key = section & COLUMN | 1;
        if (y < low) {
            build(low == Integer.MAX_VALUE ? 0 : low - y, y);
        }
        int slot = slot(keys, key);
        if (keys[slot] == 0 && used * 2 >= keys.length) {
            build(0, low);
            slot = slot(keys, key);
        }
        if (!ownTable) {
            keys = keys.clone();
            columns = columns.clone();
            ownTable = true;
        }
        if (keys[slot] == 0) {
            keys[slot] = key;
            used++;
        }
        DataLayer[] column = columns[slot];
        int length = Math.max(column == null ? 0 : column.length, y - low + 1);
        if (column == null || !ownColumn[slot] || length != column.length) {
            column = column == null ? new DataLayer[length] : Arrays.copyOf(column, length);
            columns[slot] = column;
            ownColumn[slot] = true;
        }
        DataLayer old = column[y - low];
        column[y - low] = layer;
        return old;
    }

    public @Nullable DataLayer remove(long section) {
        return get(section) == null ? null : put(section, null);
    }

    private static boolean hasData(DataLayer @Nullable [] column) {
        if (column != null) {
            for (DataLayer layer : column) {
                if (layer != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A new table without the empty columns; every column moves up by this many sections. */
    private void build(int shift, int newLow) {
        long[] oldKeys = keys;
        DataLayer[][] oldColumns = columns;
        int live = 0;
        for (DataLayer[] column : oldColumns) {
            if (hasData(column)) {
                live++;
            }
        }
        int size = Math.max(16, HashCommon.nextPowerOfTwo(live * 4 + 1));
        keys = new long[size];
        columns = new DataLayer[size][];
        ownColumn = new boolean[size];
        ownTable = true;
        used = 0;
        low = newLow;
        for (int i = 0; i < oldKeys.length; i++) {
            DataLayer[] column = oldColumns[i];
            if (!hasData(column)) {
                continue;
            }
            DataLayer[] moved = new DataLayer[column.length + shift];
            System.arraycopy(column, 0, moved, shift, column.length);
            int slot = slot(keys, oldKeys[i]);
            keys[slot] = oldKeys[i];
            columns[slot] = moved;
            ownColumn[slot] = true;
            used++;
        }
    }
}
