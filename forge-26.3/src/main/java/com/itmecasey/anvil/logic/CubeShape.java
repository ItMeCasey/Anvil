package com.itmecasey.anvil.logic;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.OffsetDoubleList;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A full block somewhere in the world: three numbers instead of three lists, and a collision without a binary search. */
public final class CubeShape extends VoxelShape {
    private static final double EPSILON = 1.0E-7;
    private final VoxelShape block;
    private final double x;
    private final double y;
    private final double z;

    public CubeShape(VoxelShape block, DiscreteVoxelShape cells, double x, double y, double z) {
        super(cells);
        this.block = block;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    private double start(Direction.Axis axis) {
        return switch (axis) {
            case X -> this.x;
            case Y -> this.y;
            case Z -> this.z;
        };
    }

    @Override
    public DoubleList getCoords(Direction.Axis axis) {
        return new OffsetDoubleList(this.block.getCoords(axis), this.start(axis));
    }

    @Override
    protected double get(Direction.Axis axis, int i) {
        return i + this.start(axis);
    }

    @Override
    public double min(Direction.Axis axis) {
        return this.start(axis);
    }

    @Override
    public double max(Direction.Axis axis) {
        return 1.0 + this.start(axis);
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public double collide(Direction.Axis axis, AABB moving, double distance) {
        if (Math.abs(distance) < EPSILON) {
            return 0.0;
        }
        return switch (axis) {
            case X -> beside(this.y, moving.minY, moving.maxY) && beside(this.z, moving.minZ, moving.maxZ) ? along(this.x, moving.minX, moving.maxX, distance) : distance;
            case Y -> beside(this.x, moving.minX, moving.maxX) && beside(this.z, moving.minZ, moving.maxZ) ? along(this.y, moving.minY, moving.maxY, distance) : distance;
            case Z -> beside(this.x, moving.minX, moving.maxX) && beside(this.y, moving.minY, moving.maxY) ? along(this.z, moving.minZ, moving.maxZ, distance) : distance;
        };
    }

    private static boolean beside(double start, double min, double max) {
        return min + EPSILON < 1.0 + start && max - EPSILON >= 0.0 + start;
    }

    private static double along(double start, double min, double max, double distance) {
        if (distance > 0.0) {
            if (max - EPSILON < 0.0 + start) {
                double gap = 0.0 + start - max;
                if (gap >= -EPSILON) {
                    return Math.min(distance, gap);
                }
            }
        } else if (distance < 0.0 && min + EPSILON >= 1.0 + start) {
            double gap = 1.0 + start - min;
            if (gap <= EPSILON) {
                return Math.max(distance, gap);
            }
        }
        return distance;
    }
}
