package com.itmecasey.anvil.forge.dev;

import java.lang.management.ManagementFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.event.TickEvent;

/** Client baseline (ANVIL_BENCH=1): waits on the title screen, reports load time and heap, then quits. */
public final class ClientBench {
    private static int ticks;

    private ClientBench() {
    }

    public static void install() {
        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> {
            Minecraft game = Minecraft.getInstance();
            if (ticks == 0 && !(game.screen instanceof TitleScreen)) {
                return;
            }
            ticks++;
            if (ticks == 1) {
                System.out.println("BENCH title_ms=" + ManagementFactory.getRuntimeMXBean().getUptime());
            } else if (ticks == 200) {
                System.gc();
                System.out.println("BENCH heap_used_mb=" + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576);
                SelfTest.checkStates();
                System.out.println("BENCH DONE");
                game.stop();
            }
        });
    }
}
