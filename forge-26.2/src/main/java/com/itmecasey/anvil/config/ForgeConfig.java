package com.itmecasey.anvil.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;

/** The switches as a Forge config: config/anvil-common.toml, one section per module. */
public final class ForgeConfig {
    public static final Map<String, ForgeConfigSpec.BooleanValue> VALUES = new LinkedHashMap<>();
    public static final ForgeConfigSpec SPEC = build();

    private ForgeConfig() {
    }

    private static ForgeConfigSpec build() {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        String section = "";
        for (String name : Switches.ALL) {
            if (NotNeeded.HERE.contains(name)) {
                continue;
            }
            String module = name.substring(0, name.indexOf('.'));
            if (!module.equals(section)) {
                if (!section.isEmpty()) {
                    builder.pop();
                }
                builder.comment(About.SECTIONS.get(module), "Changes apply after a restart.").push(module);
                section = module;
            }
            VALUES.put(name, builder.comment(About.SWITCHES.get(name)).define(name.substring(module.length() + 1), true));
        }
        return builder.pop().build();
    }
}
