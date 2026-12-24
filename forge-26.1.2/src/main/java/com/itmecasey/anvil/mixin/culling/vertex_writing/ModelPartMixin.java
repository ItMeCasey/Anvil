package com.itmecasey.anvil.mixin.culling.vertex_writing;

import com.itmecasey.anvil.culling.ModelVertices;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ModelPart.class)
public abstract class ModelPartMixin {
    /** A mod's own kind of cube is asked to draw itself. */
    @Redirect(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart$Cube;compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void anvil$writeBox(ModelPart.Cube cube, PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
        if (cube.getClass() != ModelPart.Cube.class || !((ModelVertices.Box) cube).anvil$write(pose, builder, light, overlay, color)) {
            cube.compile(pose, builder, light, overlay, color);
        }
    }
}
