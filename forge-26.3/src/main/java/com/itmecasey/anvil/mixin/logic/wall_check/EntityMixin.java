package com.itmecasey.anvil.mixin.logic.wall_check;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow public boolean noPhysics;
    @Shadow private EntityDimensions dimensions;
    @Shadow private Level level;

    /** Is the head inside a block? Asked for every mob every tick; the same blocks in the same order, without a stream. */
    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void anvil$loop(CallbackInfoReturnable<Boolean> cir) {
        if (this.noPhysics) {
            return;
        }
        float width = this.dimensions.width() * 0.8F;
        AABB eyes = AABB.ofSize(((Entity) (Object) this).getEyePosition(), width, 1.0E-6, width);
        int x1 = Mth.floor(eyes.maxX);
        int y1 = Mth.floor(eyes.maxY);
        int z1 = Mth.floor(eyes.maxZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = Mth.floor(eyes.minZ); z <= z1; z++) {
            for (int y = Mth.floor(eyes.minY); y <= y1; y++) {
                for (int x = Mth.floor(eyes.minX); x <= x1; x++) {
                    BlockState state = this.level.getBlockState(pos.set(x, y, z));
                    if (!state.isAir() && state.isSuffocating(this.level, pos)
                            && Shapes.joinIsNotEmpty(state.getCollisionShape(this.level, pos).move(pos), Shapes.create(eyes), BooleanOp.AND)) {
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        }
        cir.setReturnValue(false);
    }
}
