package com.itmecasey.anvil.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SwitchesTest {
    @Test
    void newFileHasEverySwitchOn(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("config/anvil.properties");
        Switches switches = Switches.load(file);
        assertTrue(Switches.ALL.stream().allMatch(switches::on));
        assertEquals(Switches.ALL.size() + 1, Files.readAllLines(file).size());
    }

    @Test
    void oldFileKeepsItsValuesAndGainsNewSwitches(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("anvil.properties");
        Files.writeString(file, "memory.quads=false\n");
        assertFalse(Switches.load(file).on("memory.quads"));
        Switches again = Switches.load(file);
        assertFalse(again.on("memory.quads"));
        assertTrue(again.on("logic.hopper_sleep"));
    }

    @Test
    void sharedPartIsOnWhileOneOfItsSwitchesIs(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("anvil.properties");
        Files.writeString(file, "logic.resting_items=false\n");
        assertTrue(Switches.load(file).on("logic.resting"));
        Files.writeString(file, "logic.resting_items=false\nlogic.resting_orbs=false\n");
        assertFalse(Switches.load(file).on("logic.resting"));
    }

    /** Nothing Anvil changes in the game may be without a line in the config, and no line may do nothing. */
    @Test
    void everyMixinHasItsSwitchAndEverySwitchItsMixin() throws Exception {
        var used = new java.util.TreeSet<String>();
        for (String module : List.of("memory", "logic", "culling", "network", "startup", "worldgen")) {
            try (var in = Switches.class.getResourceAsStream("/anvil." + module + ".mixins.json")) {
                var name = java.util.regex.Pattern.compile("\"([a-z_]+)\\.[A-Z]\\w*\"").matcher(new String(in.readAllBytes()));
                while (name.find()) {
                    used.add(module + "." + name.group(1));
                }
            }
        }
        var expected = new java.util.TreeSet<>(Switches.ALL);
        expected.addAll(Switches.SHARED.keySet());
        assertEquals(expected, used);
    }

    @Test
    void mixinPackageNamesTheSwitch() {
        assertEquals("memory.quads", Switches.switchOf("a.mixin", "a.mixin.memory.quads.QuadBuilderMixin"));
        assertThrows(IllegalArgumentException.class, () -> Switches.defaults().on("memory.nothing"));
    }
}
