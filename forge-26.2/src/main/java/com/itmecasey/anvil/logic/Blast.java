package com.itmecasey.anvil.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** What one explosion has already looked up. */
public final class Blast {
    /** Goes up with every block change on a server, so an exposure is never reused across one. */
    public static int blockChanges;

    /** The game's own rules for a block depend on the block and its place only; a mod's may not. */
    private static final ClassValue<Boolean> PLAIN_SOURCE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return isGame(Overrides.owner(type, "getBlockExplosionResistance", float.class, Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, FluidState.class, float.class))
                    && isGame(Overrides.owner(type, "shouldBlockExplode", boolean.class, Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, float.class));
        }
    };

    private Blast() {
    }

    private static boolean isGame(@Nullable Class<?> type) {
        return type != null && type.getName().startsWith("net.minecraft.");
    }

    public static boolean plainRules(ExplosionDamageCalculator rules, @Nullable Entity source) {
        return isGame(rules.getClass()) && (source == null || !(rules instanceof EntityBasedExplosionDamageCalculator) || PLAIN_SOURCE.get(source.getClass()));
    }

    /** One block on the way of the rays. */
    public static final class Cell {
        public final BlockPos pos;
        public final BlockState state;
        public final boolean outside;
        /** What a ray loses here, or 0. */
        public final float loss;
        public boolean blown;

        public Cell(BlockPos pos, BlockState state, boolean outside, float loss) {
            this.pos = pos;
            this.state = state;
            this.outside = outside;
            this.loss = loss;
        }
    }

    /** Entities of one class in the same place are equally exposed. */
    public record Place(Class<?> type, AABB box) {
    }
}
