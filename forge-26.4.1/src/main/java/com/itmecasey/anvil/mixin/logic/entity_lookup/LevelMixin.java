package com.itmecasey.anvil.mixin.logic.entity_lookup;

import com.itmecasey.anvil.logic.Solid;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Level.class)
public abstract class LevelMixin implements LevelAccessor {
    @Shadow
    protected abstract LevelEntityGetter<Entity> getEntities();

    /** Replaces the interface default: only entities that can block movement are tested. */
    @Override
    public List<VoxelShape> getEntityCollisions(@Nullable Entity source, AABB testArea) {
        if (testArea.getSize() < 1.0E-7) {
            return List.of();
        }
        AABB area = testArea.inflate(1.0E-7);
        Predicate<Entity> blocks = source == null ? EntitySelector.CAN_BE_COLLIDED_WITH : EntitySelector.NO_SPECTATORS.and(source::canCollideWith);
        List<Entity> found;
        if (Solid.onlyStopsAtSolid(source) && !Solid.searchesItself((Level) (Object) this) && this.getEntities() instanceof Solid.Lookup lookup) {
            found = new ArrayList<>();
            lookup.anvil$collectSolid(area, entity -> {
                if (entity != source && blocks.test(entity)) {
                    found.add(entity);
                }
            });
            for (var part : ((Level) (Object) this).getPartEntities()) {
                if (part != source && part.getParent() != source && blocks.test(part) && area.intersects(part.getBoundingBox())) {
                    found.add(part);
                }
            }
        } else {
            found = this.getEntities(source, area, blocks);
        }
        if (found.isEmpty()) {
            return List.of();
        }
        ImmutableList.Builder<VoxelShape> shapes = ImmutableList.builderWithExpectedSize(found.size());
        for (Entity entity : found) {
            shapes.add(Shapes.create(entity.getBoundingBox()));
        }
        return shapes.build();
    }
}
