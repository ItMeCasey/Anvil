package com.itmecasey.anvil.culling;

import com.itmecasey.anvil.mixin.culling.entities.EntityRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Player;

/** Decides which entities may be left out when blocks cover them. */
public final class EntityCulling {
    /** Renderers that decide themselves what is visible draw outside the box (guardian beams, fishing lines). */
    private static final ClassValue<Boolean> DECIDES_ITSELF = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> renderer) {
            try {
                return renderer.getMethod("shouldRender", Entity.class, Frustum.class, double.class, double.class, double.class).getDeclaringClass() != EntityRenderer.class;
            } catch (NoSuchMethodException e) {
                return true;
            }
        }
    };

    private EntityCulling() {
    }

    public static boolean isHidden(Entity entity) {
        Minecraft game = Minecraft.getInstance();
        // Name tags, outlines and leashes show through or beyond blocks.
        if (entity instanceof Player || entity.hasCustomName() || entity == game.getCameraEntity()
                || entity instanceof Leashable leashable && leashable.isLeashed() || game.shouldEntityAppearGlowing(entity)) {
            return false;
        }
        EntityRenderer<?, ?> renderer = game.getEntityRenderDispatcher().getRenderer(entity);
        EntityRendererAccessor access = (EntityRendererAccessor) renderer;
        return !DECIDES_ITSELF.get(renderer.getClass()) && access.anvil$canBeCulled(entity)
                && Occlusion.isHidden((Occlusion.Tracked) entity, access.anvil$cullingBox(entity).inflate(Occlusion.MARGIN));
    }
}
