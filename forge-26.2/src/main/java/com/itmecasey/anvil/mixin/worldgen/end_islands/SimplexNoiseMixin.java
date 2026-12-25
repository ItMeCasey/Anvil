package com.itmecasey.anvil.mixin.worldgen.end_islands;

import com.itmecasey.anvil.worldgen.IslandMemory;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SimplexNoise.class)
public abstract class SimplexNoiseMixin implements IslandMemory.Holder {
    @Unique private volatile @Nullable IslandMemory anvil$islands;

    @Override
    public IslandMemory anvil$islands() {
        IslandMemory islands = this.anvil$islands;
        if (islands == null) {
            this.anvil$islands = islands = new IslandMemory();
        }
        return islands;
    }
}
