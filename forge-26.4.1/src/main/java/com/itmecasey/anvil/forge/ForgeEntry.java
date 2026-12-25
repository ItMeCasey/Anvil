package com.itmecasey.anvil.forge;

import com.itmecasey.anvil.ModInfo;
import com.itmecasey.anvil.config.ConfigScreen;
import com.itmecasey.anvil.config.ForgeConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class ForgeEntry {
    public ForgeEntry(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.COMMON, ForgeConfig.SPEC);
        if (FMLEnvironment.dist.isClient()) {
            ConfigScreen.register(context);
        }
        if (System.getenv("ANVIL_BENCH") != null) {
            String bench = FMLEnvironment.dist.isClient() ? "ClientBench" : "world".equals(System.getenv("ANVIL_BENCH")) ? "WorldRun" : System.getenv("ANVIL_BENCH").startsWith("gen") ? "GenRun" : "Bench";
            try {
                Class.forName("com.itmecasey.anvil.forge.dev." + bench).getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("ANVIL_BENCH needs a -PdevTools build", e);
            }
        }
        if (System.getenv("MOD_SELFTEST") != null || System.getenv("ANVIL_SELFTEST") != null) {
            try {
                Class.forName("com.itmecasey.anvil.forge.dev.SelfTest").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MOD_SELFTEST is set but the self test is not in this build (run with -PdevTools)", e);
            }
        }
    }
}
