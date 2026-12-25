package com.itmecasey.anvil.mixin.logic.light_sources;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSkyLightSources.class)
public abstract class ChunkSkyLightSourcesMixin {
    @Shadow @Final private int minY;

    @Shadow
    private static boolean isEdgeOccluded(BlockState topState, BlockState bottomState) {
        throw new AssertionError();
    }

    /** Down to the first block that stops the sky. Most blocks on the way have no shape for light, so nothing is compared. */
    @Inject(method = "findLowestSourceY", at = @At("HEAD"), cancellable = true)
    private void anvil$descend(ChunkAccess chunk, int topSectionIndex, int x, int z, CallbackInfoReturnable<Integer> cir) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState above = air;
        for (int index = topSectionIndex; index >= 0; index--) {
            LevelChunkSection section = chunk.getSection(index);
            if (section.hasOnlyAir()) {
                above = air;
                continue;
            }
            for (int y = 15; y >= 0; y--) {
                BlockState state = section.getBlockState(x, y, z);
                if (state.getLightDampening() != 0 || !(anvil$noShape(state) && anvil$noShape(above)) && isEdgeOccluded(above, state)) {
                    cir.setReturnValue(SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index), y) + 1);
                    return;
                }
                above = state;
            }
        }
        cir.setReturnValue(this.minY);
    }

    @Unique
    private static boolean anvil$noShape(BlockState state) {
        return !state.canOcclude() || !state.useShapeForLightOcclusion();
    }
}
