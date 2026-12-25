package com.itmecasey.anvil.forge.dev;

import com.itmecasey.anvil.config.ForgeConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;

/** ANVIL_BENCH=config: opens the config screen the way the mod list does, flips one switch, closes it and reads the file. */
final class ConfigCheck {
    private static final String FLIPPED = "logic.chunk_lookup";
    private static int tick;
    private static Screen screen;

    private ConfigCheck() {
    }

    static void install() {
        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> {
            Minecraft game = Minecraft.getInstance();
            if (game.gui.overlay() != null || tick == 0 && !(game.gui.screen() instanceof TitleScreen)) {
                return;
            }
            switch (++tick) {
                case 20 -> {
                    var mod = ModList.getModContainerById("anvil").orElseThrow().getModInfo();
                    screen = ConfigScreenHandler.getScreenFactoryFor(mod).orElseThrow().apply(game, game.gui.screen());
                    game.gui.setScreen(screen);
                }
                case 30 -> {
                    picture(game, "config_top");
                    List<AbstractWidget> buttons = new ArrayList<>();
                    collect(screen, buttons);
                    long named = ForgeConfig.VALUES.keySet().stream().filter(name -> buttons.stream().anyMatch(button -> button.getMessage().getString().startsWith(label(name) + ":"))).count();
                    System.out.println("BENCH config buttons=" + named + " of " + ForgeConfig.VALUES.size());
                    buttons.stream().filter(button -> button.getMessage().getString().startsWith(label(FLIPPED) + ":")).findFirst().orElseThrow()
                            .keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0, false));
                    screen.children().stream().filter(ContainerEventHandler.class::isInstance).findFirst().orElseThrow()
                            .mouseScrolled(game.getWindow().getGuiScaledWidth() / 2.0, game.getWindow().getGuiScaledHeight() / 2.0, 0, -12);
                }
                case 40 -> {
                    picture(game, "config_scrolled");
                    screen.onClose();
                }
                case 60 -> {
                    try {
                        String file = Files.readString(Path.of("config", "anvil-common.toml"));
                        long off = file.lines().filter(line -> line.endsWith("= false")).count();
                        boolean good = file.contains("chunk_lookup = false") && off == 1 && game.gui.screen() instanceof TitleScreen;
                        System.out.println("SELFTEST " + (good ? "PASS" : "FAIL") + " config screen saves one switch (" + off + " off, back at " + game.gui.screen() + ")");
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                    System.out.println("BENCH DONE");
                    game.stop();
                }
                default -> {
                }
            }
        });
    }

    private static String label(String name) {
        return Language.getInstance().getOrDefault("anvil.config." + name);
    }

    private static void collect(ContainerEventHandler parent, List<AbstractWidget> out) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof CycleButton<?> button) {
                out.add(button);
            } else if (child instanceof ContainerEventHandler more) {
                collect(more, out);
            }
        }
    }

    private static void picture(Minecraft game, String name) {
        Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(Path.of(System.getenv("ANVIL_BENCH_OUT"), name + ".png"));
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }
}
