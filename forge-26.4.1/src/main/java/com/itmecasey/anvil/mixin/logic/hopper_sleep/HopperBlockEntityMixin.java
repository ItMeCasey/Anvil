package com.itmecasey.anvil.mixin.logic.hopper_sleep;

import com.itmecasey.anvil.logic.HopperSleep;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A hopper that moved nothing repeats the search only after something it could reach has changed. Cooldown and tick time stay as in vanilla. */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin extends BlockEntity {
    /** Tries that moved nothing before the watch is set up, so a busy hopper never pays for it. */
    @Unique private static final int ANVIL$IDLE_TRIES = 2;

    @Unique private int anvil$idle;
    @Unique private int anvil$watched;
    @Unique private LevelChunk @Nullable [] anvil$chunks;
    @Unique private int[] anvil$x;
    @Unique private int[] anvil$z;
    @Unique private int[] anvil$stamps;
    /** The game makes a new one at every reload, when what may go into a slot can change too. */
    @Unique private @Nullable RecipeAccess anvil$recipes;
    @Unique private int anvil$minX;
    @Unique private int anvil$minY;
    @Unique private int anvil$minZ;
    @Unique private int anvil$maxX;
    @Unique private int anvil$maxY;
    @Unique private int anvil$maxZ;

    private HopperBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(method = "pushItemsTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;tryMoveItems(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/HopperBlockEntity;Ljava/util/function/BooleanSupplier;)Z"))
    private static boolean anvil$sleep(Level level, BlockPos pos, BlockState state, HopperBlockEntity hopper, BooleanSupplier pull, Operation<Boolean> original) {
        HopperBlockEntityMixin self = (HopperBlockEntityMixin) (Object) hopper;
        if (self.anvil$watched > 0 && self.anvil$unchanged(level)) {
            return false;
        }
        self.anvil$watched = 0;
        boolean moved = original.call(level, pos, state, hopper, pull);
        // A powered hopper returns at once in vanilla; there is nothing to save.
        if (moved || level.isClientSide() || hopper.getClass() != HopperBlockEntity.class || !state.getValue(HopperBlock.ENABLED)) {
            self.anvil$idle = 0;
            self.anvil$chunks = null;
        } else if (++self.anvil$idle >= ANVIL$IDLE_TRIES) {
            self.anvil$watch(level, pos, state.getValue(HopperBlock.FACING));
        }
        return moved;
    }

    /** A hopper does not report these two through setChanged. */
    @Inject(method = "setItem", at = @At("HEAD"))
    private void anvil$itemSet(int slot, ItemStack stack, CallbackInfo ci) {
        HopperSleep.itemsChanged(this.level, this.worldPosition);
    }

    @Inject(method = "removeItem", at = @At("HEAD"))
    private void anvil$itemRemoved(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
        HopperSleep.itemsChanged(this.level, this.worldPosition);
    }

    @Unique
    private boolean anvil$unchanged(Level level) {
        if (this.anvil$recipes != level.recipeAccess()) {
            return false;
        }
        for (int i = 0; i < this.anvil$watched; i++) {
            if (((HopperSleep.Columns) this.anvil$chunks[i]).anvil$stamp(this.anvil$x[i], this.anvil$z[i]) != this.anvil$stamps[i]) {
                return false;
            }
        }
        return !((HopperSleep.Lookup) level).anvil$hasHopperEntities(this.anvil$minX, this.anvil$minY, this.anvil$minZ, this.anvil$maxX, this.anvil$maxY, this.anvil$maxZ);
    }

    @Unique
    private void anvil$watch(Level level, BlockPos pos, Direction facing) {
        if (this.anvil$chunks == null) {
            this.anvil$chunks = new LevelChunk[4];
            this.anvil$x = new int[4];
            this.anvil$z = new int[4];
            this.anvil$stamps = new int[4];
        }
        BlockPos target = pos.relative(facing);
        if (!level.isInWorldBounds(pos.offset(1, 0, 1)) || !level.isInWorldBounds(pos.offset(-1, 0, -1))) {
            return; // Nothing to watch beyond the end of the world.
        }
        this.anvil$recipes = level.recipeAccess();
        this.anvil$add(level, pos);
        if (!this.anvil$addContainer(level, pos.above()) || !this.anvil$addContainer(level, target)) {
            this.anvil$watched = 0;
            return;
        }
        // The same margins the game uses to look entities up, around the hopper, the block above and the target.
        this.anvil$minX = SectionPos.posToSectionCoord(Math.min(pos.getX(), target.getX()) - 2.0);
        this.anvil$minY = SectionPos.posToSectionCoord(Math.min(pos.getY(), target.getY()) - 4.0);
        this.anvil$minZ = SectionPos.posToSectionCoord(Math.min(pos.getZ(), target.getZ()) - 2.0);
        this.anvil$maxX = SectionPos.posToSectionCoord(Math.max(pos.getX(), target.getX()) + 3.0);
        this.anvil$maxY = SectionPos.posToSectionCoord(pos.getY() + 2.0);
        this.anvil$maxZ = SectionPos.posToSectionCoord(Math.max(pos.getZ(), target.getZ()) + 3.0);
    }

    /** False when the block there is not one whose changes are known to be reported. */
    @Unique
    private boolean anvil$addContainer(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.hasBlockEntity()) {
            BlockEntity container = level.getBlockEntity(pos);
            if (!(container instanceof BaseContainerBlockEntity) || !container.getClass().getName().startsWith("net.minecraft.")) {
                return false;
            }
        }
        if (!state.getBlock().getClass().getName().startsWith("net.minecraft.") && (state.hasBlockEntity() || state.getBlock() instanceof WorldlyContainerHolder)) {
            return false;
        }
        this.anvil$add(level, pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            this.anvil$add(level, pos.relative(ChestBlock.getConnectedDirection(state)));
        }
        return true;
    }

    @Unique
    private void anvil$add(Level level, BlockPos pos) {
        int count = this.anvil$watched;
        for (int i = 0; i < count; i++) {
            if (this.anvil$x[i] == pos.getX() && this.anvil$z[i] == pos.getZ()) {
                return;
            }
        }
        LevelChunk chunk = level.getChunkAt(pos);
        this.anvil$chunks[count] = chunk;
        this.anvil$x[count] = pos.getX();
        this.anvil$z[count] = pos.getZ();
        this.anvil$stamps[count] = ((HopperSleep.Columns) chunk).anvil$stamp(pos.getX(), pos.getZ());
        this.anvil$watched = count + 1;
    }
}
