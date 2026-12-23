package com.itmecasey.anvil.logic;

import java.util.List;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Which entity classes can block movement. Almost none do, so collision checks can skip the rest. */
public final class Solid {
    private static final ClassValue<Boolean> BLOCKS_OTHERS = overrides("canBeCollidedWith");
    private static final ClassValue<Boolean> PICKS_WHAT_BLOCKS_IT = overrides("canCollideWith");

    private Solid() {
    }

    /** An entity section that lists its solid entities, in the order they were added. */
    public interface Section {
        @Nullable List<Entity> anvil$solid();
    }

    /** Collects solid entities whose box meets the area, in the order the game would visit them. */
    public interface Lookup {
        void anvil$collectSolid(net.minecraft.world.phys.AABB area, java.util.function.Consumer<Entity> output);
    }

    public static boolean blocksOthers(Entity entity) {
        return BLOCKS_OTHERS.get(entity.getClass());
    }

    /** Boats and minecarts also stop at pushable entities, so they need the full check. */
    public static boolean onlyStopsAtSolid(@Nullable Entity source) {
        return source == null || !PICKS_WHAT_BLOCKS_IT.get(source.getClass());
    }

    private static ClassValue<Boolean> overrides(String method) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                try {
                    return type.getMethod(method, Entity.class).getDeclaringClass() != Entity.class;
                } catch (NoSuchMethodException e) {
                    return true;
                }
            }
        };
    }
}
