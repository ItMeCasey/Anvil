package com.itmecasey.anvil.mixin.logic.line_of_sight;

import com.itmecasey.anvil.logic.Sight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "hasLineOfSight(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Block;Lnet/minecraft/world/level/ClipContext$Fluid;D)Z",
            at = @At("HEAD"), cancellable = true)
    private void anvil$look(Entity target, ClipContext.Block block, ClipContext.Fluid fluid, double eyeHeight, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (block != ClipContext.Block.COLLIDER || fluid != ClipContext.Fluid.NONE || target.level() != self.level()) {
            return;
        }
        Vec3 from = new Vec3(self.getX(), self.getEyeY(), self.getZ());
        Vec3 to = new Vec3(target.getX(), eyeHeight, target.getZ());
        cir.setReturnValue(!(to.distanceTo(from) > 128.0) && new Sight(self.level(), self).clear(from, to));
    }
}
