package com.itmecasey.anvil.config;

import com.itmecasey.anvil.ModInfo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

/** Opened by the Config button in Forge's mod list. Looks and works like the game's own option screens. */
public final class ConfigScreen extends OptionsSubScreen {
    private ConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("anvil.config"));
    }

    public static void register(ModLoadingContext context) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory(ConfigScreen::new));
    }

    @Override
    protected void addOptions() {
        String section = "";
        List<OptionInstance<?>> options = new ArrayList<>();
        for (var entry : ForgeConfig.VALUES.entrySet()) {
            String module = entry.getKey().substring(0, entry.getKey().indexOf('.'));
            if (!module.equals(section)) {
                this.show(options);
                this.list.addHeader(Component.translatable(ModInfo.ID + ".config." + module));
                section = module;
            }
            options.add(OptionInstance.createBoolean(ModInfo.ID + ".config." + entry.getKey(), entry.getValue().get(), entry.getValue()::set));
        }
        this.show(options);
    }

    private void show(List<OptionInstance<?>> options) {
        this.list.addSmall(options.toArray(OptionInstance[]::new));
        options.clear();
    }

    @Override
    public void removed() {
        ForgeConfig.SPEC.save();
    }
}
