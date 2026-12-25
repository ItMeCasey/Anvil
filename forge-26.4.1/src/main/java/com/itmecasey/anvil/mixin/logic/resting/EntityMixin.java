package com.itmecasey.anvil.mixin.logic.resting;

import com.google.common.collect.ImmutableList;
import com.itmecasey.anvil.logic.Resting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** For entities that rest only; which ones do is up to logic.resting_items and logic.resting_orbs. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @SuppressWarnings("unchecked")
    @WrapOperation(method = "collectCollidersIgnoringWorldBorder(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/lang/Iterable;"))
    private static Iterable<VoxelShape> anvil$sameColliders(Level level, Entity source, AABB box, Operation<Iterable<VoxelShape>> original) {
        if (!(source instanceof Resting.Rests rests)) {
            return original.call(level, source, box);
        }
        Resting.Answer answer = rests.anvil$resting().colliders;
        Object known = answer.recall(level, box, null);
        if (known == null) {
            known = ImmutableList.copyOf(original.call(level, source, box));
            answer.keep(level, box, null, known);
        }
        return (Iterable<VoxelShape>) known;
    }

    @SuppressWarnings("unchecked")
    @WrapOperation(method = "checkSupportingBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;findSupportingBlock(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/Optional;"))
    private Optional<BlockPos> anvil$sameSupport(Level level, Entity source, AABB box, Operation<Optional<BlockPos>> original) {
        if (!(source instanceof Resting.Rests rests)) {
            return original.call(level, source, box);
        }
        Resting.Answer answer = rests.anvil$resting().support;
        Object known = answer.recall(level, box, source.position());
        if (known == null) {
            known = original.call(level, source, box);
            answer.keep(level, box, source.position(), known);
        }
        return (Optional<BlockPos>) known;
    }
}
