package com.itmecasey.anvil.mixin.logic.random_ticks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Picks the same random positions as vanilla but only builds a position object for blocks that do something. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;isRandomlyTicking()Z"))
    private boolean anvil$tickSection(LevelChunkSection section, Operation<Boolean> original, LevelChunk chunk, int tickSpeed, @Local(ordinal = 3) int sectionIndex) {
        if (!original.call(section)) {
            return false;
        }
        ServerLevel level = (ServerLevel) (Object) this;
        LevelRandomAccessor random = (LevelRandomAccessor) level;
        ProfilerFiller profiler = Profiler.get();
        int minX = chunk.getPos().getMinBlockX();
        int minY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(sectionIndex));
        int minZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < tickSpeed; i++) {
            // Level.getBlockRandomPos; a ticking block may use it too, so the value is stored every time.
            int next = random.anvil$getRandValue() * 3 + 1013904223;
            random.anvil$setRandValue(next);
            int bits = next >> 2;
            int x = bits & 15;
            int y = bits >> 16 & 15;
            int z = bits >> 8 & 15;
            BlockState state = section.getBlockState(x, y, z);
            FluidState fluid = state.getFluidState();
            boolean tickBlock = state.isRandomlyTicking();
            if (tickBlock || fluid.isRandomlyTicking()) {
                BlockPos pos = new BlockPos(minX + x, minY + y, minZ + z);
                profiler.push("randomTick");
                if (tickBlock) {
                    state.randomTick(level, pos, level.getRandom());
                }
                if (fluid.isRandomlyTicking()) {
                    fluid.randomTick(level, pos, level.getRandom());
                }
                profiler.pop();
            }
        }
        return false; // The section is done; vanilla skips it.
    }
}
