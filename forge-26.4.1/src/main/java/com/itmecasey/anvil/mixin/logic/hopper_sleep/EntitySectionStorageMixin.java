package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(EntitySectionStorage.class)
public abstract class EntitySectionStorageMixin implements HopperSleep.Lookup {
    @Shadow @Final private Long2ObjectMap<EntitySection<?>> sections;

    @Override
    public boolean anvil$hasHopperEntities(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    EntitySection<?> section = this.sections.get(SectionPos.asLong(x, y, z));
                    if (section != null && ((HopperSleep.Section) section).anvil$hopperEntities() > 0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
