package com.itmecasey.anvil.mixin.logic.nearest_target;

import java.util.List;
import net.minecraft.server.level.ServerEntityGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** Replaces the interface defaults: one that is not nearer than the best so far is not tested, which saves its line of sight. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements ServerEntityGetter {
    @Override
    public <T extends LivingEntity> @Nullable T getNearestEntity(List<? extends T> entities, TargetingConditions conditions, @Nullable LivingEntity source, double x, double y, double z) {
        double best = 0.0;
        T result = null;
        for (T entity : entities) {
            double distance = entity.distanceToSqr(x, y, z);
            if ((result == null || distance < best) && conditions.test((ServerLevel) (Object) this, source, entity)) {
                best = distance;
                result = entity;
            }
        }
        return result;
    }

    @Override
    public @Nullable LivingEntity getNearestEntity(TagKey<EntityType<?>> tag, TargetingConditions conditions, @Nullable LivingEntity source, double x, double y, double z, AABB box) {
        return this.getNearestEntity(this.getEntitiesOfClass(LivingEntity.class, box, entity -> entity.is(tag)), conditions, source, x, y, z);
    }
}
