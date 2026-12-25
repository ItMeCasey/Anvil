package com.itmecasey.anvil.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.itmecasey.anvil.ModInfo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies a mixin only when the switch named by its package is on. */
public final class MixinPlugin implements IMixinConfigPlugin {
    private static final String ROOT = "com.itmecasey.anvil.mixin";
    private static final Switches SWITCHES = load();

    /** Forge reads configs after mixins are applied, so its file is read here first, with Forge's own reader. Forge writes and corrects it. */
    private static Switches load() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(ModInfo.ID + "-common.toml");
        if (Files.exists(file)) {
            try (CommentedFileConfig config = CommentedFileConfig.of(file)) {
                config.load();
                return Switches.of(config::get);
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(ModInfo.ID).warn("Cannot read {}; every optimization is on", file, e);
            }
        }
        return Switches.of(name -> null);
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
