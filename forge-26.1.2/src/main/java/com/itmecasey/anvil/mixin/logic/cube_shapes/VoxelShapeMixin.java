package com.itmecasey.anvil.mixin.logic.cube_shapes;

import com.itmecasey.anvil.logic.CubeShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VoxelShape.class)
public abstract class VoxelShapeMixin {
    @Shadow @Final protected DiscreteVoxelShape shape;

    @Inject(method = "move(DDD)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
    private void anvil$cube(double x, double y, double z, CallbackInfoReturnable<VoxelShape> cir) {
        VoxelShape self = (VoxelShape) (Object) this;
        if (self == Shapes.block()) {
            cir.setReturnValue(new CubeShape(self, this.shape, x, y, z));
        }
    }
}
