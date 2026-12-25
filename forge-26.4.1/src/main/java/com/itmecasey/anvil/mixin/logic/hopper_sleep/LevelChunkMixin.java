package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin implements HopperSleep.Columns {
    /** Only chunks a hopper sleeps in have this. */
    @Unique private int @Nullable [] anvil$columns;
    @Unique private int anvil$loads;

    @Override
    public void anvil$changed(int x, int z) {
        if (this.anvil$columns != null) {
            this.anvil$columns[(z & 15) << 4 | x & 15]++;
        }
    }

    @Override
    public int anvil$stamp(int x, int z) {
        if (this.anvil$columns == null) {
            this.anvil$columns = new int[256];
        }
        return this.anvil$columns[(z & 15) << 4 | x & 15] + this.anvil$loads;
    }

    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void anvil$blockChanged(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
        this.anvil$changed(pos.getX(), pos.getZ());
    }

    @Inject(method = "setBlockEntity", at = @At("HEAD"))
    private void anvil$blockEntitySet(BlockEntity blockEntity, CallbackInfo ci) {
        this.anvil$changed(blockEntity.getBlockPos().getX(), blockEntity.getBlockPos().getZ());
    }

    @Inject(method = "removeBlockEntity", at = @At("HEAD"))
    private void anvil$blockEntityRemoved(BlockPos pos, CallbackInfo ci) {
        this.anvil$changed(pos.getX(), pos.getZ());
    }

    @Inject(method = "setLoaded", at = @At("HEAD"))
    private void anvil$loadedChanged(boolean loaded, CallbackInfo ci) {
        this.anvil$loads++;
    }
}
