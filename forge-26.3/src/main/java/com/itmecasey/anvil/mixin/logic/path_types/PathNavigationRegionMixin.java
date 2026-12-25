package com.itmecasey.anvil.mixin.logic.path_types;

import com.itmecasey.anvil.logic.PathEffects;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PathNavigationRegion.class)
public abstract class PathNavigationRegionMixin implements PathEffects.Region {
    @Shadow @Final protected int centerX;
    @Shadow @Final protected int centerZ;
    @Shadow @Final protected ChunkAccess[][] chunks;

    @Override
    public boolean anvil$loadedAround(int x, int z) {
        for (int cx = (x - 1 >> 4) - this.centerX; cx <= (x + 1 >> 4) - this.centerX; cx++) {
            for (int cz = (z - 1 >> 4) - this.centerZ; cz <= (z + 1 >> 4) - this.centerZ; cz++) {
                if (cx < 0 || cx >= this.chunks.length || cz < 0 || cz >= this.chunks[cx].length || this.chunks[cx][cz] == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
