package com.itmecasey.anvil.mixin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Per-module switches. Mixins apply before Forge loads configs, so this reads its own file, config/anvil.properties. */
public final class AnvilMixinPlugin implements IMixinConfigPlugin {
    private final Properties switches = new Properties();

    @Override
    public void onLoad(String mixinPackage) {
        Path file = Path.of("config", "anvil.properties");
        try {
            if (Files.exists(file)) {
                try (Reader in = Files.newBufferedReader(file)) {
                    switches.load(in);
                }
            } else {
                switches.setProperty("memory.state_tables", "true");
                switches.setProperty("memory.face_cache", "true");
                Files.createDirectories(file.getParent());
                try (Writer out = Files.newBufferedWriter(file)) {
                    switches.store(out, "Anvil modules. Restart to apply.");
                }
            }
        } catch (IOException e) {
            LoggerFactory.getLogger("anvil").warn("Cannot read or write {}; every module stays on", file, e);
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String module = mixinClassName.contains("FaceCache") ? "memory.face_cache" : "memory.state_tables";
        return Boolean.parseBoolean(switches.getProperty(module, "true"));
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
