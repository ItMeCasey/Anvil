package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.LevelEntityGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class LevelMixin implements HopperSleep.Lookup {
    @Shadow
    protected abstract LevelEntityGetter<Entity> getEntities();

    /** Every container reports a change of its items here, or the change would not be saved. */
    @ModifyExpressionValue(method = "blockEntityChanged", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getChunkAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/chunk/LevelChunk;"))
    private LevelChunk anvil$itemsChanged(LevelChunk chunk, BlockPos pos) {
        ((HopperSleep.Columns) chunk).anvil$changed(pos.getX(), pos.getZ());
        return chunk;
    }

    @Override
    public boolean anvil$hasHopperEntities(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return !(this.getEntities() instanceof HopperSleep.Lookup lookup) || lookup.anvil$hasHopperEntities(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
