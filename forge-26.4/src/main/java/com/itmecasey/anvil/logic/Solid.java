package com.itmecasey.anvil.logic;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Which entity classes can block movement. Almost none do, so collision checks can skip the rest. */
public final class Solid {
    private static final ClassValue<Boolean> BLOCKS_OTHERS = overrides("canBeCollidedWith");
    private static final ClassValue<Boolean> PICKS_WHAT_BLOCKS_IT = overrides("canCollideWith");

    private static final ClassValue<Boolean> SEARCHES_ITSELF = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> level) {
            return Overrides.owner(level, "getEntities", List.class, Entity.class, AABB.class, Predicate.class) != Level.class;
        }
    };

    private Solid() {
    }

    /** An entity section that lists its solid entities, in the order they were added. */
    public interface Section {
        @Nullable List<Entity> anvil$solid();
    }

    /** Collects solid entities whose box meets the area, in the order the game would visit them. */
    public interface Lookup {
        void anvil$collectSolid(AABB area, java.util.function.Consumer<Entity> output);
    }

    public static boolean blocksOthers(Class<?> entity) {
        return BLOCKS_OTHERS.get(entity);
    }

    /** A mod's level that answers entity searches in its own way. */
    public static boolean searchesItself(Level level) {
        return SEARCHES_ITSELF.get(level.getClass());
    }

    /** Boats and minecarts also stop at pushable entities, so they need the full check. */
    public static boolean onlyStopsAtSolid(@Nullable Entity source) {
        return source == null || !PICKS_WHAT_BLOCKS_IT.get(source.getClass());
    }

    private static ClassValue<Boolean> overrides(String method) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                return Overrides.owner(type, method, boolean.class, Entity.class) != Entity.class;
            }
        };
    }
}
