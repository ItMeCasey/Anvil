package com.itmecasey.anvil.logic;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;

public final class Distances {
    private record Measured(LivingEntity entity, double distance) implements Comparable<Measured> {
        @Override
        public int compareTo(Measured other) {
            return Double.compare(this.distance, other.distance);
        }
    }

    private Distances() {
    }

    /** Nearest first, equal ones in their old order, each distance worked out once instead of once per comparison. */
    public static void sort(List<LivingEntity> entities, LivingEntity center) {
        Measured[] measured = new Measured[entities.size()];
        for (int i = 0; i < measured.length; i++) {
            LivingEntity entity = entities.get(i);
            measured[i] = new Measured(entity, center.distanceToSqr(entity));
        }
        Arrays.sort(measured);
        for (int i = 0; i < measured.length; i++) {
            entities.set(i, measured[i].entity);
        }
    }
}
