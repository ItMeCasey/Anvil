package com.itmecasey.anvil.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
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
    void mixinPackageNamesTheSwitch() {
        assertEquals("memory.quads", Switches.switchOf("a.mixin", "a.mixin.memory.quads.QuadBuilderMixin"));
        assertThrows(IllegalArgumentException.class, () -> Switches.defaults().on("memory.nothing"));
    }
}
