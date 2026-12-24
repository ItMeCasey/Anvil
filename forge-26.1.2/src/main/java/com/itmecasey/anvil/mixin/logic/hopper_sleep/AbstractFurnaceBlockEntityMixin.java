package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin extends BlockEntity {
    private AbstractFurnaceBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** A furnace reports only its first slot through setChanged. */
    @Inject(method = "setItem", at = @At("HEAD"))
    private void anvil$itemSet(int slot, ItemStack stack, CallbackInfo ci) {
        HopperSleep.itemsChanged(this.level, this.worldPosition);
    }
}
