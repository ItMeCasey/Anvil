package com.itmecasey.anvil.mixin.logic.entity_lookup;

import com.itmecasey.anvil.logic.Solid;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelEntityGetterAdapter.class)
public abstract class LevelEntityGetterAdapterMixin implements Solid.Lookup {
    @Shadow @Final private EntitySectionStorage<?> sectionStorage;

    @Override
    public void anvil$collectSolid(AABB area, Consumer<Entity> output) {
        ((Solid.Lookup) this.sectionStorage).anvil$collectSolid(area, output);
    }
}
