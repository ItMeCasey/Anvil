package com.itmecasey.anvil.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Whether collision shapes block a line: the answer of Level.clip, without building the hit, and reading each chunk section once. */
public final class Sight {
    private final Level level;
    private final CollisionContext context;
    private int sectionX = Integer.MIN_VALUE;
    private int sectionY;
    private int sectionZ;
    /** Null with empty false means "ask the level". */
    private @Nullable LevelChunkSection section;
    private boolean empty;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    /** A shape that can differ from entity to entity was met. */
    public boolean dynamic;

    public Sight(Level level, Entity viewer) {
        this.level = level;
        this.context = CollisionContext.of(viewer);
    }

    public boolean clear(Vec3 from, Vec3 to) {
        this.from = from;
        this.to = to;
        return BlockGetter.<Boolean, Sight>traverseBlocks(from, to, this, Sight::blocks, sight -> Boolean.TRUE);
    }

    /** False stops the line, null lets it go on. */
    private @Nullable Boolean blocks(BlockPos pos) {
        BlockState state = this.state(pos);
        if (state == null || state.isAir()) {
            return null;
        }
        this.dynamic |= state.getBlock().hasDynamicShape();
        VoxelShape shape = state.getCollisionShape(this.level, pos, this.context);
        return shape.isEmpty() || shape.clip(this.from, this.to, pos) == null ? null : Boolean.FALSE;
    }

    private @Nullable BlockState state(BlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        if (x >> 4 != this.sectionX || z >> 4 != this.sectionZ || y >> 4 != this.sectionY) {
            this.sectionX = x >> 4;
            this.sectionY = y >> 4;
            this.sectionZ = z >> 4;
            this.section = null;
            this.empty = false;
            // The client's placeholder chunks and the debug world answer differently from their sections.
            if (this.level.isInValidBounds(pos) && !this.level.isDebug()) {
                LevelChunk chunk = this.level.getChunk(x >> 4, z >> 4);
                if (chunk.getClass() == LevelChunk.class) {
                    this.section = chunk.getSection(chunk.getSectionIndex(y));
                    this.empty = this.section.hasOnlyAir();
                }
            }
        }
        if (this.empty) {
            return Blocks.AIR.defaultBlockState();
        }
        return this.section != null ? this.section.getBlockState(x & 15, y & 15, z & 15) : this.level.getBlockState(pos);
    }

    /** ServerExplosion.getSeenPercent with the same points in the same arithmetic. */
    public float seenPercent(Vec3 center, AABB box) {
        double xs = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double ys = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double zs = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double xOffset = (1.0 - Math.floor(1.0 / xs) * xs) / 2.0;
        double zOffset = (1.0 - Math.floor(1.0 / zs) * zs) / 2.0;
        if (xs < 0.0 || ys < 0.0 || zs < 0.0) {
            return 0.0F;
        }
        int hits = 0;
        int count = 0;
        for (double xx = 0.0; xx <= 1.0; xx += xs) {
            for (double yy = 0.0; yy <= 1.0; yy += ys) {
                for (double zz = 0.0; zz <= 1.0; zz += zs) {
                    double x = Mth.lerp(xx, box.minX, box.maxX);
                    double y = Mth.lerp(yy, box.minY, box.maxY);
                    double z = Mth.lerp(zz, box.minZ, box.maxZ);
                    if (this.clear(new Vec3(x + xOffset, y, z + zOffset), center)) {
                        hits++;
                    }
                    count++;
                }
            }
        }
        return (float) hits / count;
    }
}
