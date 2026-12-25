package com.itmecasey.anvil.mixin.logic.resting_items;

import com.itmecasey.anvil.logic.Resting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin implements Resting.Rests {
    @Unique private @Nullable Resting anvil$resting;

    @Override
    public Resting anvil$resting() {
        if (this.anvil$resting == null) {
            this.anvil$resting = new Resting();
        }
        return this.anvil$resting;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean anvil$stillFree(Level level, Entity asking, AABB box, Operation<Boolean> original) {
        return this.anvil$resting().noCollision(level, asking, box);
    }
}
