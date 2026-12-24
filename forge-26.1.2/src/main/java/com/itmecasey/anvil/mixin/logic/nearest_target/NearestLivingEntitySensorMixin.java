package com.itmecasey.anvil.mixin.logic.nearest_target;

import com.itmecasey.anvil.logic.Distances;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.NearestLivingEntitySensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NearestLivingEntitySensor.class)
public abstract class NearestLivingEntitySensorMixin {
    @WrapOperation(method = "doTick", at = @At(value = "INVOKE", target = "Ljava/util/List;sort(Ljava/util/Comparator;)V"))
    private void anvil$sort(List<LivingEntity> entities, Comparator<LivingEntity> comparator, Operation<Void> original, @Local(argsOnly = true) LivingEntity body) {
        Distances.sort(entities, body);
    }
}
