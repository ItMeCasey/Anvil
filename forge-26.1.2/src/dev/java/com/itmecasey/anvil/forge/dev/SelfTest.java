package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.ModInfo;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartedEvent;

/** Headless self test: runs on a real server at startup, prints SELFTEST lines and stops the server. Add a check per feature. */
public final class SelfTest {
    private static int failures;

    private SelfTest() {
    }

    public static void install() {
        ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> run(event.getServer()));
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    /** Every state, property and value: setValue must land on the state that differs in that one property only. */
    private static void checkStates() {
        long checked = 0;
        long wrong = 0;
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                for (var property : state.getProperties()) {
                    for (Comparable<?> value : property.getPossibleValues()) {
                        var next = set(state, property, value);
                        checked++;
                        boolean ok = next.getBlock() == block && next.getValue(property).equals(value)
                                && state.getProperties().stream().allMatch(other -> other == property || next.getValue(other).equals(state.getValue(other)));
                        if (!ok) {
                            wrong++;
                        }
                    }
                }
            }
        }
        check("state transitions (" + checked + " checked, " + wrong + " wrong)", checked > 0 && wrong == 0);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> net.minecraft.world.level.block.state.BlockState set(
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.block.state.properties.Property<T> property, Comparable<?> value) {
        return state.setValue(property, (T) value);
    }

    private static void run(MinecraftServer server) {
        failures = 0;
        try {
            check("server started with " + ModInfo.ID + " loaded", server.overworld() != null);
            checkStates();
        } catch (Throwable t) {
            t.printStackTrace();
            check("self test threw " + t, false);
        }
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }
}
