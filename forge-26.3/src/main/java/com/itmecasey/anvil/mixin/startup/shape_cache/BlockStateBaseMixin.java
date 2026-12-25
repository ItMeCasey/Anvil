package com.itmecasey.anvil.mixin.startup.shape_cache;

import com.itmecasey.anvil.startup.BlockShapes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    /** The field's class is private, so its name cannot be written here. */
    @Unique private static final VarHandle anvil$cache = anvil$findCache();

    @Shadow protected abstract BlockState asState();

    @Shadow public abstract VoxelShape getCollisionShape(BlockGetter level, BlockPos pos);

    @Shadow public abstract VoxelShape getBlockSupportShape(BlockGetter level, BlockPos pos);

    @Shadow public abstract boolean hasOffsetFunction();

    @Unique
    private static VarHandle anvil$findCache() {
        try {
            Class<?> type = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache");
            return MethodHandles.lookup().findVarHandle(BlockBehaviour.BlockStateBase.class, "cache", type);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** "Dynamic shape" makes the game leave the cache field alone, which is right once a shared result has been put there. */
    @WrapOperation(method = "initCache", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;hasDynamicShape()Z"))
    private boolean anvil$useShared(Block block, Operation<Boolean> original, @Share("key") LocalRef<BlockShapes.Key> shared) {
        if (original.call(block)) {
            return true;
        }
        VoxelShape collision = ((BlockBehaviourAccessor) block).anvil$collisionShape(this.asState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        if (!collision.isEmpty() && this.hasOffsetFunction()) {
            return false; // The game reports this mistake itself.
        }
        VoxelShape current = anvil$cache.get((BlockBehaviour.BlockStateBase) (Object) this) == null ? collision : this.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        BlockShapes.Key key = new BlockShapes.Key(collision, this.getBlockSupportShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), current);
        Object result = BlockShapes.get(key);
        if (result == null) {
            shared.set(key);
            return false;
        }
        anvil$cache.set((BlockBehaviour.BlockStateBase) (Object) this, result);
        return true;
    }

    @Inject(method = "initCache", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase;cache:"
            + "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase$Cache;", opcode = org.objectweb.asm.Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void anvil$share(CallbackInfo ci, @Share("key") LocalRef<BlockShapes.Key> shared) {
        if (shared.get() != null) {
            BlockShapes.put(shared.get(), anvil$cache.get((BlockBehaviour.BlockStateBase) (Object) this));
        }
    }
}
