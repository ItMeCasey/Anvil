package com.itmecasey.anvil.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies a mixin only when the switch named by its package is on. */
public final class MixinPlugin implements IMixinConfigPlugin {
    private static final String ROOT = "com.itmecasey.anvil.mixin";
    private static final Switches SWITCHES = load();

    private static Switches load() {
        Path file = Path.of("config", "anvil.properties");
        try {
            return Switches.load(file);
        } catch (IOException e) {
            LoggerFactory.getLogger("anvil").warn("Cannot read or write {}; every optimization stays on", file, e);
            return Switches.defaults();
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return SWITCHES.on(Switches.switchOf(ROOT, mixinClassName));
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
