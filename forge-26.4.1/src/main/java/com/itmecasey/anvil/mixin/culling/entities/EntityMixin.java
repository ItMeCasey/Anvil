package com.itmecasey.anvil.mixin.culling.entities;

import com.itmecasey.anvil.culling.Occlusion;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityMixin implements Occlusion.Tracked {
    @Unique private long anvil$checkAt;
    @Unique private boolean anvil$isHidden;

    @Override
    public long anvil$checkAgainAt() {
        return this.anvil$checkAt;
    }

    @Override
    public boolean anvil$hidden() {
        return this.anvil$isHidden;
    }

    @Override
    public void anvil$setHidden(boolean hidden, long checkAgainAt) {
        this.anvil$isHidden = hidden;
        this.anvil$checkAt = checkAgainAt;
    }
}
