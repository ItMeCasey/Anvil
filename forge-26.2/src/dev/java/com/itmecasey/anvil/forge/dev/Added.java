package com.itmecasey.anvil.forge.dev;

import java.util.List;

final class Added {
    private Added() {
    }

    /** What Anvil added to three game classes; nothing when their switches are off. */
    static int count() {
        int found = 0;
        for (Class<?> type : List.of(net.minecraft.server.level.ServerChunkCache.class, net.minecraft.world.level.block.entity.HopperBlockEntity.class, net.minecraft.world.level.ServerExplosion.class)) {
            for (var method : type.getDeclaredMethods()) {
                found += method.getName().contains("anvil$") ? 1 : 0;
            }
        }
        return found;
    }
}
