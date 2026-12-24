package com.itmecasey.anvil.culling;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tells whether full solid blocks cover a whole box as seen from the camera. Render thread only.
 * The sides of the box that face the camera are cut into patches. A patch is covered when, in some layer of blocks on the way, every block
 * that a line from the camera to the patch can enter is solid. So a hole of any size shows what is behind it; when in doubt, the object is shown.
 * An answer is kept for a moment, and a frame spends a limited time on new ones. Objects take turns, and one whose answer is too old is shown.
 */
public final class Occlusion {
    private static final long HIDDEN_MS = 50;
    private static final long VISIBLE_MS = 250;
    private static final long TOO_OLD_MS = 150;
    private static final long FRAME_BUDGET_NS = 1_000_000;
    /** Patches are cut in four down to this size. */
    private static final double SMALLEST = 0.3;
    private static final double MAX_SIZE = 6;
    /** View bobbing draws the picture from up to a tenth of a block beside the camera. */
    private static final double BOBBING = 0.11;
    /** Callers grow the box by this much on every side. */
    public static final double MARGIN = 0.5;
    /** The patch being looked at, low and high ends per axis, and the camera. */
    private static final double[] LOW = new double[3];
    private static final double[] HIGH = new double[3];
    private static final double[] EYE = new double[3];

    public static long hidden;
    public static long shown;
    public static long spentNs;

    private static Level level;
    private static Vec3 camera = Vec3.ZERO;
    /** The eye can be this far from the camera, along each axis. */
    private static double sway;
    private static long now;
    private static long budget;
    /** Only answers that ran out before this time are renewed, so nobody gets a second turn while others still wait. */
    private static long turn;
    private static boolean waiting;
    /** The layer that covered the last patch most likely covers the next one. */
    private static int coverAxis;
    private static int coverLayer;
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
        if (!waiting) {
            turn = now;
        }
        waiting = false;
        coverAxis = -1;
        sway = Minecraft.getInstance().options.bobView().get() ? BOBBING : 0;
        EYE[0] = camera.x;
        EYE[1] = camera.y;
        EYE[2] = camera.z;
        section = null;
        sectionX = Integer.MIN_VALUE;
        // Inside a block (spectators, sand on the head) everything would count as covered.
        ready = !Shaders.active() && !solid(Mth.floor(camera.x), Mth.floor(camera.y), Mth.floor(camera.z));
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
        long checkAt = object.anvil$checkAgainAt();
        if (now >= checkAt) {
            if (budget > 0 && checkAt <= turn) {
                long start = System.nanoTime();
                result = covered(box);
                long spent = System.nanoTime() - start;
                budget -= spent;
                spentNs += spent;
                // The spread keeps a crowd from being checked in the same frame.
                object.anvil$setHidden(result, now + (result ? HIDDEN_MS : VISIBLE_MS) + (System.identityHashCode(object) & 31));
            } else {
                waiting |= checkAt <= turn;
                result &= now - checkAt < TOO_OLD_MS;
            }
        }
        if (result) {
            hidden++;
        } else {
            shown++;
        }
        return result;
    }

    /** True only when every patch of the sides facing the camera is covered. */
    public static boolean covered(AABB box) {
        double sizeX = box.maxX - box.minX;
        double sizeY = box.maxY - box.minY;
        double sizeZ = box.maxZ - box.minZ;
        // Also false for boxes that are infinite or not a number.
        if (!(sizeX > 0 && sizeX <= MAX_SIZE && sizeY > 0 && sizeY <= MAX_SIZE && sizeZ > 0 && sizeZ <= MAX_SIZE)) {
            return false;
        }
        boolean outside = false;
        for (int axis = 0; axis < 3; axis++) {
            double low = axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ;
            double high = axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ;
            outside |= EYE[axis] + sway < low || EYE[axis] - sway > high;
            // A side the eye cannot be in front of lets nothing in that does not come through another one.
            if (EYE[axis] - sway < low && !sideCovered(box, axis, low) || EYE[axis] + sway > high && !sideCovered(box, axis, high)) {
                return false;
            }
        }
        return outside; // From inside the box it can always be seen.
    }

    private static boolean sideCovered(AABB box, int axis, double side) {
        LOW[0] = box.minX;
        LOW[1] = box.minY;
        LOW[2] = box.minZ;
        HIGH[0] = box.maxX;
        HIGH[1] = box.maxY;
        HIGH[2] = box.maxZ;
        LOW[axis] = HIGH[axis] = side;
        return patchCovered((axis + 1) % 3, (axis + 2) % 3);
    }

    /** The patch in LOW and HIGH is flat; u and v are its two directions. */
    private static boolean patchCovered(int u, int v) {
        if (coverAxis >= 0 && layerCovers(coverAxis, coverLayer)) {
            return true;
        }
        if (open((LOW[0] + HIGH[0]) / 2, (LOW[1] + HIGH[1]) / 2, (LOW[2] + HIGH[2]) / 2)) {
            return false; // Most visible things are found out here.
        }
        for (int axis = 0; axis < 3; axis++) {
            boolean up = LOW[axis] > EYE[axis];
            if (!up && HIGH[axis] >= EYE[axis]) {
                continue;
            }
            // From the first layer after the camera's own block to the one the nearest part of the patch lies in.
            int step = up ? 1 : -1;
            int last = up ? Mth.floor(LOW[axis]) : Mth.ceil(HIGH[axis]) - 1;
            for (int layer = Mth.floor(EYE[axis]) + step; up ? layer <= last : layer >= last; layer += step) {
                if (layerCovers(axis, layer)) {
                    coverAxis = axis;
                    coverLayer = layer;
                    return true;
                }
            }
        }
        double sizeU = HIGH[u] - LOW[u];
        double sizeV = HIGH[v] - LOW[v];
        if (sizeU <= SMALLEST && sizeV <= SMALLEST) {
            return false;
        }
        // Only the longer side is cut, so a tall patch becomes square first.
        int cut = sizeU >= sizeV ? u : v;
        double low = LOW[cut];
        double high = HIGH[cut];
        double middle = (low + high) / 2;
        HIGH[cut] = middle;
        boolean covered = patchCovered(u, v);
        HIGH[cut] = high;
        if (covered) {
            LOW[cut] = middle;
            covered = patchCovered(u, v);
            LOW[cut] = low;
        }
        return covered;
    }

    /** Whether the line from the camera to this point meets no solid block, the point's own block included. */
    private static boolean open(double toX, double toY, double toZ) {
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

    /** Whether all lines from the eye, wherever it sways, to the patch enter this layer of blocks, and through solid blocks only. */
    private static boolean layerCovers(int axis, int layer) {
        double eye = EYE[axis];
        double way; // From the camera to the side of the layer that faces it.
        double near; // From the camera to the nearest and the farthest part of the patch.
        double far;
        if (LOW[axis] > eye) {
            way = layer - eye;
            near = LOW[axis] - eye;
            far = HIGH[axis] - eye;
        } else if (HIGH[axis] < eye) {
            way = eye - (layer + 1);
            near = eye - HIGH[axis];
            far = eye - LOW[axis];
        } else {
            return false;
        }
        if (way <= sway || way > near) {
            return false;
        }
        double most = (way + sway) / (near + sway);
        double least = (way - sway) / (far - sway);
        double beside = sway * (1 - least) + 1.0E-6;
        int u = axis == 0 ? 1 : 0;
        int v = axis == 2 ? 1 : 2;
        int u0 = Mth.floor(EYE[u] + lower(LOW[u] - EYE[u], least, most) - beside);
        int u1 = Mth.floor(EYE[u] + upper(HIGH[u] - EYE[u], least, most) + beside);
        int v0 = Mth.floor(EYE[v] + lower(LOW[v] - EYE[v], least, most) - beside);
        int v1 = Mth.floor(EYE[v] + upper(HIGH[v] - EYE[v], least, most) + beside);
        for (int i = u0; i <= u1; i++) {
            for (int j = v0; j <= v1; j++) {
                if (!(axis == 0 ? solid(layer, i, j) : axis == 1 ? solid(i, layer, j) : solid(i, j, layer))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double lower(double offset, double least, double most) {
        return offset * (offset < 0 ? most : least);
    }

    private static double upper(double offset, double least, double most) {
        return offset * (offset < 0 ? least : most);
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
