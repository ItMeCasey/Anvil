package com.itmecasey.anvil.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SwitchesTest {
    @Test
    void everySwitchIsOnUnlessStoredAsFalse() {
        assertTrue(Switches.ALL.stream().allMatch(Switches.of(name -> null)::on));
        Switches one = Switches.of(Map.<String, Object>of("memory.quads", false, "logic.brain", "nonsense")::get);
        assertFalse(one.on("memory.quads"));
        assertTrue(one.on("logic.brain"));
        assertTrue(one.on("logic.hopper_sleep"));
    }

    @Test
    void sharedPartIsOnWhileOneOfItsSwitchesIs() {
        assertTrue(Switches.of(Map.<String, Object>of("logic.resting_items", false)::get).on("logic.resting"));
        assertFalse(Switches.of(Map.<String, Object>of("logic.resting_items", false, "logic.resting_orbs", false)::get).on("logic.resting"));
    }

    @Test
    void everySwitchHasAName() throws Exception {
        try (var in = Switches.class.getResourceAsStream("/assets/anvil/lang/en_us.json")) {
            String names = new String(in.readAllBytes());
            for (String name : Switches.ALL) {
                assertTrue(names.contains("\"anvil.config." + name + "\""), name);
            }
        }
    }

    @Test
    void everySwitchAndSectionIsExplained() {
        assertEquals(new java.util.TreeSet<>(Switches.ALL), new java.util.TreeSet<>(About.SWITCHES.keySet()));
        for (String name : Switches.ALL) {
            assertTrue(About.SWITCHES.get(name)[0].length() > 20, name);
            assertTrue(About.SECTIONS.containsKey(name.substring(0, name.indexOf('.'))), name);
        }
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
        assertTrue(expected.removeAll(NotNeeded.HERE) || NotNeeded.HERE.isEmpty());
        expected.addAll(Switches.SHARED.keySet());
        assertEquals(expected, used);
    }

    @Test
    void mixinPackageNamesTheSwitch() {
        assertEquals("memory.quads", Switches.switchOf("a.mixin", "a.mixin.memory.quads.QuadBuilderMixin"));
        assertThrows(IllegalArgumentException.class, () -> Switches.of(name -> null).on("memory.nothing"));
    }
}
