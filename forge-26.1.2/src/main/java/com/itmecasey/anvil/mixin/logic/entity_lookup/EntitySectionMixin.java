package com.itmecasey.anvil.mixin.logic.entity_lookup;

import com.itmecasey.anvil.logic.Solid;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntitySection.class)
public abstract class EntitySectionMixin implements Solid.Section {
    @Unique private @Nullable List<Entity> anvil$solidEntities;

    @Override
    public @Nullable List<Entity> anvil$solid() {
        return this.anvil$solidEntities;
    }

    @Inject(method = "add", at = @At("RETURN"))
    private void anvil$add(EntityAccess added, CallbackInfo ci) {
        if (added instanceof Entity entity && Solid.blocksOthers(entity.getClass())) {
            if (this.anvil$solidEntities == null) {
                this.anvil$solidEntities = new ArrayList<>(2);
            }
            this.anvil$solidEntities.add(entity);
        }
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void anvil$remove(EntityAccess removed, CallbackInfoReturnable<Boolean> cir) {
        if (this.anvil$solidEntities != null && this.anvil$solidEntities.remove(removed) && this.anvil$solidEntities.isEmpty()) {
            this.anvil$solidEntities = null;
        }
    }
}
