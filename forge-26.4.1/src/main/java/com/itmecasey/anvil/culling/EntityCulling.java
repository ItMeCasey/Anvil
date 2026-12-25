package com.itmecasey.anvil.culling;

import com.itmecasey.anvil.logic.Overrides;
import com.itmecasey.anvil.mixin.culling.entities.EntityRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Decides which entities may be left out when blocks cover them. */
public final class EntityCulling {
    /** Renderers that decide themselves what is visible draw outside the box (guardian beams, fishing lines). */
    private static final ClassValue<Boolean> DECIDES_ITSELF = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> renderer) {
            return Overrides.owner(renderer, "shouldRender", boolean.class, Entity.class, Frustum.class, double.class, double.class, double.class) != EntityRenderer.class;
        }
    };

    private EntityCulling() {
    }

    public static boolean isHidden(Entity entity, float partialTicks) {
        Minecraft game = Minecraft.getInstance();
        // Name tags, outlines and leashes show through or beyond blocks.
        if (entity instanceof Player || entity.hasCustomName() || entity == game.getCameraEntity()
                || entity instanceof Leashable leashable && leashable.isLeashed() || seenThroughBlocks(entity) || largerThanItsBox(entity) || game.shouldEntityAppearGlowing(entity)) {
            return false;
        }
        EntityRenderer<?, ?> renderer = game.getEntityRenderDispatcher().getRenderer(entity);
        EntityRendererAccessor access = (EntityRendererAccessor) renderer;
        return !DECIDES_ITSELF.get(renderer.getClass()) && access.anvil$canBeCulled(entity)
                && Occlusion.isHidden((Occlusion.Tracked) entity, reach(access.anvil$cullingBox(entity, partialTicks)).inflate(Occlusion.MARGIN));
    }

    /** A hitbox is square, but a horse's head, a wolf's tail or a phantom's wings are longer than it is wide. */
    private static AABB reach(AABB box) {
        double side = 0.25 + 0.25 * Math.max(box.maxX - box.minX, box.maxZ - box.minZ);
        return new AABB(box.minX - side, box.minY, box.minZ - side, box.maxX + side, box.maxY + 0.25, box.maxZ + side);
    }

    /** Lying down, falling over and markers: the hitbox shrinks or stands still, the model does not. A phantom's wings outgrow every margin. */
    private static boolean largerThanItsBox(Entity entity) {
        return entity instanceof LivingEntity living && (living.deathTime > 0 || living.hasPose(Pose.SLEEPING) || living instanceof Phantom) || entity instanceof ArmorStand stand && stand.isMarker();
    }

    private static boolean seenThroughBlocks(Entity entity) {
        return entity instanceof Display.TextDisplay text && text.textRenderState() != null && (text.textRenderState().flags() & Display.TextDisplay.FLAG_SEE_THROUGH) != 0;
    }
}
