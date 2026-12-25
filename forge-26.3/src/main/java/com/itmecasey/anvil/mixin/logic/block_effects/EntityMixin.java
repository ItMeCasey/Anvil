package com.itmecasey.anvil.mixin.logic.block_effects;

import com.itmecasey.anvil.logic.Moved;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.debug.DebugSubscriptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow private Level level;

    @Shadow
    protected abstract AABB makeBoundingBox(Vec3 position);

    /** Which blocks did it pass through? Mostly none: when all blocks around the whole way are air, the game's walk from block to block finds nothing. */
    @Inject(method = "checkInsideBlocks(Ljava/util/List;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;)V", at = @At("HEAD"), cancellable = true)
    private void anvil$onlyAir(List<?> movements, InsideBlockEffectApplier.StepBasedCollector collector, CallbackInfo ci) {
        if (this.level.isDebug() || this.level instanceof ServerLevel server && server.getServer().debugSubscribers().hasAnySubscriberFor(DebugSubscriptions.ENTITY_BLOCK_INTERSECTIONS)) {
            return;
        }
        for (Object movement : movements) {
            if (!(movement instanceof Moved moved) || !this.anvil$onlyAir(this.makeBoundingBox(moved.from()), this.makeBoundingBox(moved.to()))) {
                return;
            }
        }
        ci.cancel();
    }

    /** The game shrinks the box by 0.00001; a little less here, so rounding cannot leave a block out, and the floor below is not in it. */
    @Unique
    private boolean anvil$onlyAir(AABB from, AABB to) {
        double shrink = 9.0E-6;
        int x0 = Mth.floor(Math.min(from.minX, to.minX) + shrink);
        int y0 = Mth.floor(Math.min(from.minY, to.minY) + shrink);
        int z0 = Mth.floor(Math.min(from.minZ, to.minZ) + shrink);
        int x1 = Mth.floor(Math.max(from.maxX, to.maxX) - shrink);
        int y1 = Mth.floor(Math.max(from.maxY, to.maxY) - shrink);
        int z1 = Mth.floor(Math.max(from.maxZ, to.maxZ) - shrink);
        if (x1 < x0 || y1 < y0 || z1 < z0 || (long) x1 - x0 >= 48 || (long) y1 - y0 >= 48 || (long) z1 - z0 >= 48 || (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 48
                || x0 < -Level.MAX_LEVEL_SIZE || z0 < -Level.MAX_LEVEL_SIZE || x1 >= Level.MAX_LEVEL_SIZE || z1 >= Level.MAX_LEVEL_SIZE) {
            return false;
        }
        for (int chunkX = x0 >> 4; chunkX <= x1 >> 4; chunkX++) {
            for (int chunkZ = z0 >> 4; chunkZ <= z1 >> 4; chunkZ++) {
                LevelChunk chunk = this.level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null || chunk.getClass() != LevelChunk.class) {
                    return false;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int sectionY = y0 >> 4; sectionY <= y1 >> 4; sectionY++) {
                    int index = chunk.getSectionIndexFromSectionY(sectionY);
                    if (index < 0 || index >= sections.length || sections[index].hasOnlyAir()) {
                        continue;
                    }
                    LevelChunkSection section = sections[index];
                    for (int y = Math.max(y0, sectionY << 4); y <= Math.min(y1, (sectionY << 4) + 15); y++) {
                        for (int z = Math.max(z0, chunkZ << 4); z <= Math.min(z1, (chunkZ << 4) + 15); z++) {
                            for (int x = Math.max(x0, chunkX << 4); x <= Math.min(x1, (chunkX << 4) + 15); x++) {
                                if (!section.getBlockState(x & 15, y & 15, z & 15).isAir()) {
                                    return false;
                                }
                            }
                        }
                    }
                }
            }
        }
        return true;
    }
}
