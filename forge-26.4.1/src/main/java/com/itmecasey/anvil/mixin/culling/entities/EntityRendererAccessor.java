package com.itmecasey.anvil.mixin.culling.entities;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererAccessor {
    @Invoker("getBoundingBoxForCulling")
    AABB anvil$cullingBox(Entity entity, float partialTicks);

    @Invoker("affectedByCulling")
    boolean anvil$canBeCulled(Entity entity);
}
