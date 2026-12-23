package com.itmecasey.anvil.culling;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tells whether full solid blocks cover every sampled point of a box as seen from the camera. Render thread only.
 * An answer is kept for a moment, and a frame spends a limited time on new ones; until its turn comes an object keeps its last answer.
 */
public final class Occlusion {
    private static final long HIDDEN_MS = 50;
    private static final long VISIBLE_MS = 250;
    private static final long FRAME_BUDGET_NS = 1_000_000;
    /** Half a block, with the half block of margin around the box, so a one-block hole cannot fall between two samples. */
    private static final double SPACING = 0.5;
    private static final double MAX_SIZE = 6;

    public static long hidden;
    public static long shown;
    public static long spentNs;

    private static Level level;
    private static Vec3 camera = Vec3.ZERO;
    private static long now;
    private static long budget;
    private static boolean ready;
    private static int sectionX;
    private static int sectionY;
    private static int sectionZ;
    private static LevelChunkSection section;

    private Occlusion() {
    }

    /** The last answer, stored on the entity or block entity. */
    public interface Tracked {
        long anvil$checkAgainAt();

        boolean anvil$hidden();

        void anvil$setHidden(boolean hidden, long checkAgainAt);
    }

    public static void beginFrame(Level currentLevel, Vec3 cameraPosition) {
        level = currentLevel;
        camera = cameraPosition;
        now = System.nanoTime() / 1_000_000;
        budget = FRAME_BUDGET_NS;
        section = null;
        sectionX = Integer.MIN_VALUE;
        // Inside a block (spectators, sand on the head) everything would count as covered.
        ready = !solid(Mth.floor(camera.x), Mth.floor(camera.y), Mth.floor(camera.z));
    }

    /** Drops the references to the world when the frame is over. */
    public static void endFrame() {
        level = null;
        section = null;
        ready = false;
    }

    public static boolean isHidden(Tracked object, AABB box) {
        if (!ready) {
            return false;
        }
        boolean result = object.anvil$hidden();
        if (now >= object.anvil$checkAgainAt() && budget > 0) {
            long start = System.nanoTime();
            result = covered(box);
            long spent = System.nanoTime() - start;
            budget -= spent;
            spentNs += spent;
            // The spread keeps a crowd from being checked in the same frame.
            object.anvil$setHidden(result, now + (result ? HIDDEN_MS : VISIBLE_MS) + (System.identityHashCode(object) & 31));
        }
        if (result) {
            hidden++;
        } else {
            shown++;
        }
        return result;
    }

    /** True only when no sampled point on the sides facing the camera can be seen. */
    static boolean covered(AABB box) {
        double sizeX = box.maxX - box.minX;
        double sizeY = box.maxY - box.minY;
        double sizeZ = box.maxZ - box.minZ;
        // Also false for boxes that are infinite or not a number.
        if (!(sizeX > 0 && sizeX <= MAX_SIZE && sizeY > 0 && sizeY <= MAX_SIZE && sizeZ > 0 && sizeZ <= MAX_SIZE) || box.contains(camera)) {
            return false;
        }
        int stepsX = Mth.ceil(sizeX / SPACING);
        int stepsY = Mth.ceil(sizeY / SPACING);
        int stepsZ = Mth.ceil(sizeZ / SPACING);
        if (camera.x < box.minX || camera.x > box.maxX) {
            double x = camera.x < box.minX ? box.minX : box.maxX;
            for (int i = 0; i <= stepsY; i++) {
                for (int j = 0; j <= stepsZ; j++) {
                    if (seen(x, box.minY + sizeY * i / stepsY, box.minZ + sizeZ * j / stepsZ)) {
                        return false;
                    }
                }
            }
        }
        if (camera.z < box.minZ || camera.z > box.maxZ) {
            double z = camera.z < box.minZ ? box.minZ : box.maxZ;
            for (int i = 0; i <= stepsY; i++) {
                for (int j = 0; j <= stepsX; j++) {
                    if (seen(box.minX + sizeX * j / stepsX, box.minY + sizeY * i / stepsY, z)) {
                        return false;
                    }
                }
            }
        }
        if (camera.y < box.minY || camera.y > box.maxY) {
            double y = camera.y < box.minY ? box.minY : box.maxY;
            for (int i = 0; i <= stepsX; i++) {
                for (int j = 0; j <= stepsZ; j++) {
                    if (seen(box.minX + sizeX * i / stepsX, y, box.minZ + sizeZ * j / stepsZ)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Walks the blocks between the camera and the point, the point's own block included. */
    private static boolean seen(double toX, double toY, double toZ) {
        int x = Mth.floor(camera.x);
        int y = Mth.floor(camera.y);
        int z = Mth.floor(camera.z);
        int left = Math.abs(Mth.floor(toX) - x) + Math.abs(Mth.floor(toY) - y) + Math.abs(Mth.floor(toZ) - z);
        double dx = toX - camera.x;
        double dy = toY - camera.y;
        double dz = toZ - camera.z;
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double perX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double perY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double perZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        double nextX = dx == 0 ? Double.POSITIVE_INFINITY : (dx > 0 ? x + 1 - camera.x : camera.x - x) * perX;
        double nextY = dy == 0 ? Double.POSITIVE_INFINITY : (dy > 0 ? y + 1 - camera.y : camera.y - y) * perY;
        double nextZ = dz == 0 ? Double.POSITIVE_INFINITY : (dz > 0 ? z + 1 - camera.z : camera.z - z) * perZ;
        while (left-- > 0) {
            if (nextX <= nextY && nextX <= nextZ) {
                x += stepX;
                nextX += perX;
            } else if (nextY <= nextZ) {
                y += stepY;
                nextY += perY;
            } else {
                z += stepZ;
                nextZ += perZ;
            }
            if (solid(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static boolean solid(int x, int y, int z) {
        if (x >> 4 != sectionX || y >> 4 != sectionY || z >> 4 != sectionZ) {
            sectionX = x >> 4;
            sectionY = y >> 4;
            sectionZ = z >> 4;
            section = null;
            int index = level.getSectionIndexFromSectionY(sectionY);
            if (index >= 0 && index < level.getSectionsCount() && level.getChunkSource().getChunkNow(sectionX, sectionZ) instanceof LevelChunk chunk) {
                LevelChunkSection found = chunk.getSections()[index];
                section = found.hasOnlyAir() ? null : found;
            }
        }
        if (section == null) {
            return false;
        }
        BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
        return state.isSolidRender();
    }
}
