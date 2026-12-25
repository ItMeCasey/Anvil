package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntitySection.class)
public abstract class EntitySectionMixin implements HopperSleep.Section {
    @Unique private int anvil$hopperEntityCount;

    @Override
    public int anvil$hopperEntities() {
        return this.anvil$hopperEntityCount;
    }

    @Inject(method = "add", at = @At("RETURN"))
    private void anvil$add(EntityAccess entity, CallbackInfo ci) {
        if (entity instanceof ItemEntity || entity instanceof Container) {
            this.anvil$hopperEntityCount++;
        }
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void anvil$remove(EntityAccess entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (entity instanceof ItemEntity || entity instanceof Container)) {
            this.anvil$hopperEntityCount--;
        }
    }
}
