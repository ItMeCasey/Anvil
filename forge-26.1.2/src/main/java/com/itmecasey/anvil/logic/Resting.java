package com.itmecasey.anvil.logic;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the blocks around a thing that lies still answered last time. It asks the same three questions every tick; the answer holds while it asks for the same box
 * and no block in the chunk sections around it has changed. Only blocks whose collision shape follows from the block state alone are remembered.
 */
public final class Resting {
    private static final int MOST_BLOCKS = 256;
    private static final Map<Class<?>, Boolean> OWN_COLLISION = new ConcurrentHashMap<>();

    public final Answer free = new Answer();
    public final Answer colliders = new Answer();
    public final Answer support = new Answer();

    /** Implemented by the entities that remember. */
    public interface Rests {
        Resting anvil$resting();
    }

    /** Implemented by chunk sections: a number that differs after every change of a block. */
    public interface Counted {
        int anvil$changes();
    }

    public static final class Answer {
        private @Nullable AABB box;
        private @Nullable Vec3 place;
        private @Nullable Object value;
        private LevelChunkSection @Nullable [] sections;
        private int @Nullable [] changes;

        /** The remembered answer, or null when it has to be worked out. */
        public @Nullable Object recall(Level level, AABB box, @Nullable Vec3 place) {
            if (this.value == null || !this.same(box, place)) {
                return null;
            }
            if (!this.unchanged(level)) {
                this.value = null;
                return null;
            }
            return this.value;
        }

        /** Remembers from the second time on, so things that move cost one comparison. */
        public void keep(Level level, AABB box, @Nullable Vec3 place, Object value) {
            this.value = this.same(box, place) && this.look(level) ? value : null;
            this.box = box;
            this.place = place;
        }

        private boolean same(AABB box, @Nullable Vec3 place) {
            return this.box != null && this.box.equals(box) && (place == null ? this.place == null : place.equals(this.place));
        }

        private boolean unchanged(Level level) {
            AABB box = this.box;
            int at = 0;
            for (int chunkX = from(box.minX) >> 4; chunkX <= to(box.maxX) >> 4; chunkX++) {
                for (int chunkZ = from(box.minZ) >> 4; chunkZ <= to(box.maxZ) >> 4; chunkZ++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                    if (chunk == null) {
                        return false;
                    }
                    for (int sectionY = from(box.minY) >> 4; sectionY <= to(box.maxY) >> 4; sectionY++, at++) {
                        LevelChunkSection section = section(chunk, sectionY);
                        if (section != this.sections[at] || section != null && ((Counted) section).anvil$changes() != this.changes[at]) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** Notes the sections around the box; false when one of the blocks there may change its shape without a block change. */
        private boolean look(Level level) {
            AABB box = this.box;
            int x0 = from(box.minX);
            int y0 = from(box.minY);
            int z0 = from(box.minZ);
            int x1 = to(box.maxX);
            int y1 = to(box.maxY);
            int z1 = to(box.maxZ);
            if (level.isDebug() || (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > MOST_BLOCKS) {
                return false;
            }
            int count = ((x1 >> 4) - (x0 >> 4) + 1) * ((y1 >> 4) - (y0 >> 4) + 1) * ((z1 >> 4) - (z0 >> 4) + 1);
            this.sections = new LevelChunkSection[count];
            this.changes = new int[count];
            int at = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int chunkX = x0 >> 4; chunkX <= x1 >> 4; chunkX++) {
                for (int chunkZ = z0 >> 4; chunkZ <= z1 >> 4; chunkZ++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                    if (chunk == null || chunk.getClass() != LevelChunk.class) {
                        return false;
                    }
                    for (int sectionY = y0 >> 4; sectionY <= y1 >> 4; sectionY++, at++) {
                        LevelChunkSection section = section(chunk, sectionY);
                        this.sections[at] = section;
                        if (section == null) {
                            continue;
                        }
                        this.changes[at] = ((Counted) section).anvil$changes();
                        if (section.hasOnlyAir()) {
                            continue;
                        }
                        for (int y = Math.max(y0, sectionY << 4); y <= Math.min(y1, (sectionY << 4) + 15); y++) {
                            for (int z = Math.max(z0, chunkZ << 4); z <= Math.min(z1, (chunkZ << 4) + 15); z++) {
                                for (int x = Math.max(x0, chunkX << 4); x <= Math.min(x1, (chunkX << 4) + 15); x++) {
                                    if (!fixed(section.getBlockState(x & 15, y & 15, z & 15))) {
                                        return false;
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return true;
        }

        private static @Nullable LevelChunkSection section(LevelChunk chunk, int sectionY) {
            int index = chunk.getSectionIndexFromSectionY(sectionY);
            return index >= 0 && index < chunk.getSections().length ? chunk.getSections()[index] : null;
        }

        /** The blocks a collision search looks at reach one further than the box on every side. */
        private static int from(double least) {
            return Mth.floor(least - 1.0E-7) - 1;
        }

        private static int to(double most) {
            return Mth.floor(most + 1.0E-7) + 1;
        }
    }

    private static boolean fixed(BlockState state) {
        return state.isAir() || !state.hasBlockEntity() && !state.getBlock().hasDynamicShape() && !OWN_COLLISION.computeIfAbsent(state.getBlock().getClass(), Resting::ownCollision);
    }

    /** Powder snow, scaffolding and the like decide by who is asking. */
    private static boolean ownCollision(Class<?> block) {
        for (Class<?> type = block; type != null && type != BlockBehaviour.class; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (method.getName().equals("getCollisionShape")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** CollisionGetter.noCollision, with the part about blocks remembered. */
    public boolean noCollision(Level level, net.minecraft.world.entity.@Nullable Entity asking, AABB box) {
        Object known = this.free.recall(level, box, null);
        if (known == null) {
            known = level.noBlockCollision(asking, box);
            this.free.keep(level, box, null, known);
        }
        return (Boolean) known && level.noEntityCollision(asking, box) && level.noBorderCollision(asking, box);
    }
}
