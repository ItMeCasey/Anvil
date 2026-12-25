package com.itmecasey.anvil.config;

import java.util.Set;

/** The switches that would do nothing in this version of the game: it does that work by itself, or has none of it to do. They are not in its config. */
public final class NotNeeded {
    public static final Set<String> HERE = Set.of("worldgen.noise", "worldgen.terrain_fill", "worldgen.function_hashes", "worldgen.chunk_lookup", "culling.quad_hashes");

    private NotNeeded() {
    }
}
