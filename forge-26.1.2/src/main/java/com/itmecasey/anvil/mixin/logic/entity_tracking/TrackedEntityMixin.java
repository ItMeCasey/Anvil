package com.itmecasey.anvil.mixin.logic.entity_tracking;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class TrackedEntityMixin {
    @Shadow @Final Entity entity;
    @Shadow @Final private Set<ServerPlayerConnection> seenBy;

    @Shadow
    private int getEffectiveRange() {
        throw new AssertionError();
    }

    /** Who rides on it, and who on them? Nearly always nobody, and then no stream has to be built to find that out. */
    @WrapOperation(method = "getEffectiveRange", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getIndirectPassengers()Ljava/lang/Iterable;"))
    private Iterable<Entity> anvil$noRiders(Entity entity, Operation<Iterable<Entity>> original) {
        return entity.getPassengers().isEmpty() ? entity.getPassengers() : original.call(entity);
    }

    /** Seen by nobody and too far away for this player as well: nothing changes. */
    @Inject(method = "updatePlayer", at = @At("HEAD"), cancellable = true)
    private void anvil$far(ServerPlayer player, CallbackInfo ci) {
        if (this.seenBy.isEmpty() && player != this.entity) {
            double x = player.getX() - this.entity.getX();
            double z = player.getZ() - this.entity.getZ();
            double range = this.getEffectiveRange();
            if (x * x + z * z > range * range) {
                ci.cancel();
            }
        }
    }
}
