package com.itmecasey.anvil.mixin.memory.identifiers;

import com.itmecasey.anvil.memory.Names;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Identifier.class)
public abstract class IdentifierMixin {
    @Shadow @Final @Mutable private String namespace;
    @Shadow @Final @Mutable private String path;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void anvil$shareStrings(CallbackInfo ci) {
        this.namespace = Names.namespace(this.namespace);
        this.path = Names.path(this.path);
    }
}
