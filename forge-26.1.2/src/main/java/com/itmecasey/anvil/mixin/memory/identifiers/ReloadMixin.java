package com.itmecasey.anvil.mixin.memory.identifiers;

import com.itmecasey.anvil.memory.Names;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SimpleReloadInstance.class)
public abstract class ReloadMixin {
    @Shadow
    public abstract CompletableFuture<?> done();

    @Inject(method = "startTasks", at = @At("HEAD"))
    private void anvil$started(CallbackInfo ci) {
        Names.reloadStarted();
    }

    @Inject(method = "startTasks", at = @At("RETURN"))
    private void anvil$finished(CallbackInfo ci) {
        this.done().whenComplete((result, error) -> Names.reloadFinished());
    }
}
