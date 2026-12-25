package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelEntityGetterAdapter.class)
public abstract class LevelEntityGetterAdapterMixin implements HopperSleep.Lookup {
    @Shadow @Final private EntitySectionStorage<?> sectionStorage;

    @Override
    public boolean anvil$hasHopperEntities(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return ((HopperSleep.Lookup) this.sectionStorage).anvil$hasHopperEntities(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
