package com.itmecasey.anvil.config;

import java.util.Set;

/** The switches this version of the game has no use for, because it does the same by itself. They are not in its config. */
public final class NotNeeded {
    public static final Set<String> HERE = Set.of("worldgen.noise", "worldgen.terrain_fill", "worldgen.function_hashes", "worldgen.chunk_lookup");

    private NotNeeded() {
    }
}
