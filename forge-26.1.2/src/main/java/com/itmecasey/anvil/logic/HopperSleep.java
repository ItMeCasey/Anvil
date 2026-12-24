package com.itmecasey.anvil.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** What an idle hopper watches. It sleeps only when every block it can reach is vanilla and nothing near it is an item or a container entity. */
public final class HopperSleep {
    private HopperSleep() {
    }

    /** For containers that change without setChanged. */
    public static void itemsChanged(@Nullable Level level, BlockPos pos) {
        if (level != null && !level.isClientSide() && level.isLoaded(pos)) {
            ((Columns) level.getChunkAt(pos)).anvil$changed(pos.getX(), pos.getZ());
        }
    }

    /** A chunk that counts changes per block column. */
    public interface Columns {
        void anvil$changed(int x, int z);

        /** Differs from every earlier value once anything in the column changed or the chunk was unloaded. */
        int anvil$stamp(int x, int z);
    }

    /** An entity section that counts item entities and container entities. */
    public interface Section {
        int anvil$hopperEntities();
    }

    /** Section coordinates, both ends included. */
    public interface Lookup {
        boolean anvil$hasHopperEntities(int minX, int minY, int minZ, int maxX, int maxY, int maxZ);
    }
}
