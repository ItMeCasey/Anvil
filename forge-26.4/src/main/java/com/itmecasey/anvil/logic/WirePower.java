package com.itmecasey.anvil.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * How strong should a wire be? Asks the same blocks in the same order as the game, which reads up to 60 blocks one by one through the chunk map for it.
 * Here the chunk section is kept from one block to the next, and air and the wire itself, which never answer, are not asked.
 */
public final class WirePower {
    private static final Direction[] SIDES = Direction.values();

    private final ServerLevel level;
    private final RedstoneWireBlock wire;
    private final int minY;
    private final int maxY;
    private int sectionX = Integer.MIN_VALUE;
    private int sectionY;
    private int sectionZ;
    /** Null while the last section has nothing but air. */
    private LevelChunkSection section;

    /** Implemented by the wire block: while it looks for power, wires must not give any. */
    public interface Quiet {
        void anvil$shouldSignal(boolean on);
    }

    private WirePower(ServerLevel level, RedstoneWireBlock wire) {
        this.level = level;
        this.wire = wire;
        this.minY = level.getMinY();
        this.maxY = level.getMaxY();
    }

    public static int target(ServerLevel level, BlockPos pos, RedstoneWireBlock wire) {
        WirePower power = new WirePower(level, wire);
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        ((Quiet) wire).anvil$shouldSignal(false);
        int best = power.fromBlocks(x, y, z);
        ((Quiet) wire).anvil$shouldSignal(true);
        return best == 15 ? best : Math.max(best, power.fromWires(x, y, z));
    }

    private BlockState state(int x, int y, int z) {
        if (y < this.minY || y > this.maxY || x < -Level.MAX_LEVEL_SIZE || z < -Level.MAX_LEVEL_SIZE || x >= Level.MAX_LEVEL_SIZE || z >= Level.MAX_LEVEL_SIZE) {
            return this.level.getBlockState(new BlockPos(x, y, z));
        }
        if (x >> 4 != this.sectionX || z >> 4 != this.sectionZ || y >> 4 != this.sectionY) {
            LevelChunk chunk = this.level.getChunk(x >> 4, z >> 4);
            if (chunk.getClass() != LevelChunk.class) {
                return chunk.getBlockState(new BlockPos(x, y, z));
            }
            this.sectionX = x >> 4;
            this.sectionY = y >> 4;
            this.sectionZ = z >> 4;
            LevelChunkSection found = chunk.getSections()[chunk.getSectionIndex(y)];
            this.section = found.hasOnlyAir() ? null : found;
        }
        return this.section == null ? Blocks.AIR.defaultBlockState() : this.section.getBlockState(x & 15, y & 15, z & 15);
    }

    private boolean silent(BlockState state) {
        return state == Blocks.AIR.defaultBlockState() || state.getBlock() == this.wire;
    }

    /** SignalGetter.getBestNeighborSignal. */
    private int fromBlocks(int x, int y, int z) {
        int best = 0;
        for (Direction side : SIDES) {
            int atX = x + side.getStepX();
            int atY = y + side.getStepY();
            int atZ = z + side.getStepZ();
            BlockState state = this.state(atX, atY, atZ);
            if (this.silent(state)) {
                continue;
            }
            BlockPos at = new BlockPos(atX, atY, atZ);
            int signal = state.getSignal(this.level, at, side);
            if (state.shouldCheckWeakPower(this.level, at, side)) {
                signal = Math.max(signal, this.through(atX, atY, atZ));
            }
            if (signal >= 15) {
                return 15;
            }
            best = Math.max(best, signal);
        }
        return best;
    }

    /** SignalGetter.getDirectSignalTo: what the blocks around a solid block send into it. */
    private int through(int x, int y, int z) {
        int best = 0;
        for (Direction side : SIDES) {
            int atX = x + side.getStepX();
            int atY = y + side.getStepY();
            int atZ = z + side.getStepZ();
            BlockState state = this.state(atX, atY, atZ);
            if (!this.silent(state)) {
                best = Math.max(best, state.getDirectSignal(this.level, new BlockPos(atX, atY, atZ), side));
                if (best >= 15) {
                    return best;
                }
            }
        }
        return best;
    }

    /** RedstoneWireEvaluator.getIncomingWireSignal. */
    private int fromWires(int x, int y, int z) {
        int best = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int atX = x + side.getStepX();
            int atZ = z + side.getStepZ();
            BlockState state = this.state(atX, y, atZ);
            if (state.getBlock() == this.wire) {
                best = Math.max(best, state.getValue(RedstoneWireBlock.POWER));
            }
            if (this.solid(state, atX, y, atZ)) {
                if (!this.solid(this.state(x, y + 1, z), x, y + 1, z)) {
                    best = Math.max(best, this.wire(this.state(atX, y + 1, atZ)));
                }
            } else {
                best = Math.max(best, this.wire(this.state(atX, y - 1, atZ)));
            }
        }
        return Math.max(0, best - 1);
    }

    private int wire(BlockState state) {
        return state.getBlock() == this.wire ? state.getValue(RedstoneWireBlock.POWER) : 0;
    }

    private boolean solid(BlockState state, int x, int y, int z) {
        return !this.silent(state) && state.isRedstoneConductor(this.level, new BlockPos(x, y, z));
    }
}
