package com.itmecasey.anvil.mixin.logic.entity_lookup;

import com.itmecasey.anvil.logic.Solid;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.SectionPos;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.Continuation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntitySectionStorage.class)
public abstract class EntitySectionStorageMixin<T extends EntityAccess> implements Solid.Lookup {
    @Unique private static final int ANVIL$MAX_DIRECT = 64;

    @Shadow @Final private Long2ObjectMap<EntitySection<T>> sections;

    @Shadow
    public abstract void forEachAccessibleNonEmptySection(AABB bb, AbortableIterationConsumer<EntitySection<T>> output);

    /** Small areas look their few sections up directly; vanilla walks every section of each 16-block slice. */
    @Inject(method = "forEachAccessibleNonEmptySection", at = @At("HEAD"), cancellable = true)
    private void anvil$direct(AABB bb, AbortableIterationConsumer<EntitySection<T>> output, CallbackInfo ci) {
        int xMin = SectionPos.posToSectionCoord(bb.minX - 2.0);
        int yMin = SectionPos.posToSectionCoord(bb.minY - 4.0);
        int zMin = SectionPos.posToSectionCoord(bb.minZ - 2.0);
        int xMax = SectionPos.posToSectionCoord(bb.maxX + 2.0);
        int yMax = SectionPos.posToSectionCoord(bb.maxY);
        int zMax = SectionPos.posToSectionCoord(bb.maxZ + 2.0);
        if (xMax < xMin || yMax < yMin || zMax < zMin
                // Each side first: the product of three sides as long as the world overflows.
                || (long) xMax - xMin >= ANVIL$MAX_DIRECT || (long) yMax - yMin >= ANVIL$MAX_DIRECT || (long) zMax - zMin >= ANVIL$MAX_DIRECT
                || (xMax - xMin + 1) * (yMax - yMin + 1) * (zMax - zMin + 1) > ANVIL$MAX_DIRECT) {
            return;
        }
        ci.cancel();
        // Same order as the sorted section keys: 0 and up first, then the negatives.
        for (int x = xMin; x <= xMax; x++) {
            for (int z = anvil$first(zMin, zMax), zs = zMax - zMin; zs >= 0; zs--, z = anvil$next(z, zMin, zMax)) {
                for (int y = anvil$first(yMin, yMax), ys = yMax - yMin; ys >= 0; ys--, y = anvil$next(y, yMin, yMax)) {
                    EntitySection<T> section = this.sections.get(SectionPos.asLong(x, y, z));
                    if (section != null && !section.isEmpty() && section.getStatus().isAccessible() && output.accept(section).shouldAbort()) {
                        return;
                    }
                }
            }
        }
    }

    @Unique
    private static int anvil$first(int min, int max) {
        return min < 0 && max >= 0 ? 0 : min;
    }

    @Unique
    private static int anvil$next(int value, int min, int max) {
        return value == max ? min : value + 1;
    }

    @Override
    public void anvil$collectSolid(AABB area, Consumer<Entity> output) {
        this.forEachAccessibleNonEmptySection(area, section -> {
            List<Entity> solid = ((Solid.Section) section).anvil$solid();
            if (solid != null) {
                for (Entity entity : solid) {
                    if (entity.getBoundingBox().intersects(area)) {
                        output.accept(entity);
                    }
                }
            }
            return Continuation.CONTINUE;
        });
    }
}
