package com.itmecasey.anvil.mixin.logic.block_collision;

import com.google.common.collect.AbstractIterator;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Cursor3D;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockCollisions.class)
public abstract class BlockCollisionsMixin<T> extends AbstractIterator<T> {
    @Shadow @Final private AABB box;
    @Shadow @Final private CollisionContext context;
    @Shadow @Final private BlockPos.MutableBlockPos pos;
    @Shadow @Final @Mutable private @Nullable VoxelShape entityShape;
    @Shadow @Final private CollisionGetter collisionGetter;
    @Shadow @Final private boolean onlySuffocatingBlocks;
    @Shadow @Final private BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider;

    /** The game's own cursor is not used here. */
    @Unique private static final Cursor3D ANVIL$NO_CURSOR = new Cursor3D(0, 0, 0, 0, 0, 0);

    @Unique private boolean anvil$started;
    @Unique private int anvil$x0;
    @Unique private int anvil$y0;
    @Unique private int anvil$z0;
    @Unique private int anvil$x1;
    @Unique private int anvil$y1;
    @Unique private int anvil$z1;
    @Unique private int anvil$x;
    @Unique private int anvil$y;
    @Unique private int anvil$z;
    @Unique private @Nullable BlockGetter anvil$chunk;
    @Unique private int anvil$sectionX = Integer.MIN_VALUE;
    @Unique private int anvil$sectionY;
    @Unique private int anvil$sectionZ;
    /** Set for plain chunks only; null with anvil$empty false means "ask the chunk". */
    @Unique private @Nullable LevelChunkSection anvil$section;
    @Unique private boolean anvil$empty;

    /** Only blocks that are not full cubes are compared with it, so it is made when the first one comes. */
    @Redirect(method = "<init>(Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/AABB;ZLjava/util/function/BiFunction;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;create(Lnet/minecraft/world/phys/AABB;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private @Nullable VoxelShape anvil$later(AABB box) {
        return null;
    }

    @Redirect(method = "<init>(Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/AABB;ZLjava/util/function/BiFunction;)V",
            at = @At(value = "NEW", target = "(IIIIII)Lnet/minecraft/core/Cursor3D;"))
    private Cursor3D anvil$noCursor(int x0, int y0, int z0, int x1, int y1, int z1) {
        return ANVIL$NO_CURSOR;
    }

    @Shadow
    private @Nullable BlockGetter getChunk(int x, int z) {
        throw new AssertionError();
    }

    /**
     * @author ItMeCasey
     * @reason the same blocks in the same order, reading each chunk section once and skipping air before its shape is looked up
     */
    @Overwrite
    @Override
    protected T computeNext() {
        if (!this.anvil$started) {
            this.anvil$started = true;
            this.anvil$x0 = Mth.floor(this.box.minX - 1.0E-7) - 1;
            this.anvil$x1 = Mth.floor(this.box.maxX + 1.0E-7) + 1;
            this.anvil$y0 = Mth.floor(this.box.minY - 1.0E-7) - 1;
            this.anvil$y1 = Mth.floor(this.box.maxY + 1.0E-7) + 1;
            this.anvil$z0 = Mth.floor(this.box.minZ - 1.0E-7) - 1;
            this.anvil$z1 = Mth.floor(this.box.maxZ + 1.0E-7) + 1;
            this.anvil$x = this.anvil$x0;
            this.anvil$y = this.anvil$y0;
            this.anvil$z = this.anvil$z0;
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        while (this.anvil$z <= this.anvil$z1) {
            int x = this.anvil$x;
            int y = this.anvil$y;
            int z = this.anvil$z;
            if (x == this.anvil$x1) {
                this.anvil$x = this.anvil$x0;
                if (y == this.anvil$y1) {
                    this.anvil$y = this.anvil$y0;
                    this.anvil$z = z + 1;
                } else {
                    this.anvil$y = y + 1;
                }
            } else {
                this.anvil$x = x + 1;
            }
            // How many sides of the search box this block touches: 3 is a corner, which can never matter.
            int sides = (x == this.anvil$x0 || x == this.anvil$x1 ? 1 : 0) + (y == this.anvil$y0 || y == this.anvil$y1 ? 1 : 0)
                    + (z == this.anvil$z0 || z == this.anvil$z1 ? 1 : 0);
            if (sides == 3) {
                continue;
            }
            if (x >> 4 != this.anvil$sectionX || z >> 4 != this.anvil$sectionZ || y >> 4 != this.anvil$sectionY) {
                this.anvil$enterSection(x, y, z);
            }
            if (this.anvil$empty) {
                continue;
            }
            BlockGetter chunk = this.anvil$chunk;
            this.pos.set(x, y, z);
            BlockState state = this.anvil$section != null ? this.anvil$section.getBlockState(x & 15, y & 15, z & 15) : chunk.getBlockState(this.pos);
            if (state == air
                    || sides == 2 && !state.is(Blocks.MOVING_PISTON)
                    || sides == 1 && !state.hasLargeCollisionShape()
                    || this.onlySuffocatingBlocks && !state.isSuffocating(chunk, this.pos)) {
                continue;
            }
            VoxelShape blockShape = this.context.getCollisionShape(state, this.collisionGetter, this.pos);
            if (blockShape == Shapes.block()) {
                if (this.box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) {
                    return this.resultProvider.apply(this.pos, blockShape.move(this.pos));
                }
            } else if (!blockShape.isEmpty()) {
                VoxelShape shape = blockShape.move(this.pos);
                if (this.entityShape == null) {
                    this.entityShape = Shapes.create(this.box);
                }
                if (Shapes.joinIsNotEmpty(shape, this.entityShape, BooleanOp.AND)) {
                    return this.resultProvider.apply(this.pos, shape);
                }
            }
        }
        return this.endOfData();
    }

    @Unique
    private void anvil$enterSection(int x, int y, int z) {
        this.anvil$sectionX = x >> 4;
        this.anvil$sectionY = y >> 4;
        this.anvil$sectionZ = z >> 4;
        this.anvil$section = null;
        this.anvil$chunk = this.getChunk(x, z);
        this.anvil$empty = this.anvil$chunk == null;
        // Client placeholder chunks and the debug world answer differently from their sections.
        if (this.anvil$chunk != null && this.anvil$chunk.getClass() == LevelChunk.class) {
            LevelChunk chunk = (LevelChunk) this.anvil$chunk;
            if (!chunk.getLevel().isDebug()) {
                int index = chunk.getSectionIndex(y);
                LevelChunkSection section = index >= 0 && index < chunk.getSections().length ? chunk.getSections()[index] : null;
                this.anvil$empty = section == null || section.hasOnlyAir();
                this.anvil$section = section;
            }
        }
    }
}
