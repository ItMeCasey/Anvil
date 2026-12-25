package com.itmecasey.anvil.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/** One switch per optimization, in config/anvil.properties. Read before any game class loads, so it uses plain Java only. */
public final class Switches {
    public static final List<String> ALL = List.of(
            "memory.state_tables", "memory.face_cache", "memory.quads", "memory.identifiers", "memory.unbaked_models",
            "logic.entity_lookup", "logic.block_collision", "logic.poi_search", "logic.hopper_sleep",
            "logic.scheduled_ticks", "logic.random_ticks", "logic.fluid_spread",
            "logic.path_types", "logic.brain", "logic.line_of_sight", "logic.nearest_target", "logic.explosions",
            "logic.light_spread", "logic.light_storage", "logic.light_sources", "logic.cube_shapes", "logic.block_effects",
            "logic.wall_check", "logic.chunk_lookup", "logic.entity_tracking", "logic.redstone_wire", "logic.resting_items", "logic.resting_orbs",
            "culling.entities", "culling.block_entities", "culling.gui_batching", "culling.particle_batching",
            "culling.vertex_writing", "culling.terrain_blocks", "culling.terrain_light", "culling.visibility_graph", "culling.quad_sorting",
            "culling.terrain_draws", "culling.biome_colors",
            "network.compression", "network.poi_saving",
            "startup.model_dependencies", "startup.multipart_models", "startup.shape_cache",
            "worldgen.noise", "worldgen.end_islands", "worldgen.terrain_fill", "worldgen.function_hashes",
            "worldgen.surface_rules", "worldgen.biome_search", "worldgen.block_writes", "worldgen.chunk_lookup");

    /** Mixin packages that are no switch but are needed by several: applied when one of those is on. */
    static final Map<String, List<String>> SHARED = Map.of("logic.resting", List.of("logic.resting_items", "logic.resting_orbs"));

    private final Map<String, Boolean> values = new TreeMap<>();

    private Switches() {
        ALL.forEach(name -> values.put(name, true));
    }

    /** Reads the file and writes it back when a switch is missing; unknown lines are dropped. */
    public static Switches load(Path file) throws IOException {
        Switches switches = new Switches();
        Properties stored = new Properties();
        if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file)) {
                stored.load(in);
            }
        }
        for (String name : ALL) {
            String value = stored.getProperty(name);
            if (value != null) {
                switches.values.put(name, !value.trim().equalsIgnoreCase("false"));
            }
        }
        if (!stored.stringPropertyNames().containsAll(ALL)) {
            List<String> lines = new ArrayList<>(List.of("# Anvil optimizations. Restart to apply."));
            ALL.forEach(name -> lines.add(name + "=" + switches.values.get(name)));
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, lines);
        }
        return switches;
    }

    public static Switches defaults() {
        return new Switches();
    }

    public boolean on(String name) {
        if (SHARED.containsKey(name)) {
            return SHARED.get(name).stream().anyMatch(this::on);
        }
        Boolean value = values.get(name);
        if (value == null) {
            throw new IllegalArgumentException("No Anvil switch named " + name);
        }
        return value;
    }

    /** "root.memory.quads.QuadBuilderMixin" belongs to the switch "memory.quads". */
    public static String switchOf(String root, String mixinClass) {
        String path = mixinClass.substring(root.length() + 1);
        return path.substring(0, path.lastIndexOf('.'));
    }
}
