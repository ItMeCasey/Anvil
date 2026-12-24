package com.itmecasey.anvil.mixin.worldgen.terrain_fill;

import com.itmecasey.anvil.worldgen.CellCursor;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(NoiseChunk.class)
public abstract class NoiseChunkMixin implements CellCursor {
    @Shadow @Final private int cellWidth;
    @Shadow @Final private int cellHeight;
    @Shadow private boolean interpolating;
    @Shadow private boolean fillingCell;
    @Shadow private int cellStartBlockX;
    @Shadow private int cellStartBlockY;
    @Shadow private int cellStartBlockZ;
    @Shadow private int inCellX;
    @Shadow private int inCellY;
    @Shadow private int inCellZ;
    @Shadow private long interpolationCounter;
    @Shadow private int arrayIndex;
    @Unique private double anvil$factorX;
    @Unique private double anvil$factorY;
    @Unique private double anvil$factorZ;
    @Unique private int anvil$stepX;

    @Override
    public int anvil$cellWidth() {
        return this.cellWidth;
    }

    @Override
    public int anvil$cellHeight() {
        return this.cellHeight;
    }

    @Override
    public boolean anvil$fillsCell(Object provider) {
        return provider == this && this.fillingCell && this.interpolating;
    }

    @Override
    public void anvil$endCell(int length) {
        this.inCellX = this.cellWidth - 1;
        this.inCellY = 0;
        this.inCellZ = this.cellWidth - 1;
        this.arrayIndex = length;
    }

    @Override
    public double anvil$factorX() {
        return this.anvil$factorX;
    }

    @Override
    public double anvil$factorY() {
        return this.anvil$factorY;
    }

    @Override
    public double anvil$factorZ() {
        return this.anvil$factorZ;
    }

    @Override
    public int anvil$stepX() {
        return this.anvil$stepX;
    }

    /**
     * @author ItMeCasey
     * @reason Interpolators work their value out when it is read, not at every block
     */
    @Overwrite
    public void updateForY(int posY, double factorY) {
        this.inCellY = posY - this.cellStartBlockY;
        this.anvil$factorY = factorY;
        this.anvil$stepX++;
    }

    /**
     * @author ItMeCasey
     * @reason See updateForY
     */
    @Overwrite
    public void updateForX(int posX, double factorX) {
        this.inCellX = posX - this.cellStartBlockX;
        this.anvil$factorX = factorX;
        this.anvil$stepX++;
    }

    /**
     * @author ItMeCasey
     * @reason See updateForY
     */
    @Overwrite
    public void updateForZ(int posZ, double factorZ) {
        this.inCellZ = posZ - this.cellStartBlockZ;
        this.interpolationCounter++;
        this.anvil$factorZ = factorZ;
    }

    /**
     * @author ItMeCasey
     * @reason Cell sizes are powers of two, so no divisions
     */
    @Overwrite
    public NoiseChunk forIndex(int cellIndex) {
        int width = this.cellWidth;
        if ((width & width - 1) == 0) {
            int shift = Integer.numberOfTrailingZeros(width);
            this.inCellZ = cellIndex & width - 1;
            this.inCellX = cellIndex >> shift & width - 1;
            this.inCellY = this.cellHeight - 1 - (cellIndex >> shift + shift);
        } else {
            int row = Math.floorDiv(cellIndex, width);
            this.inCellZ = Math.floorMod(cellIndex, width);
            this.inCellX = Math.floorMod(row, width);
            this.inCellY = this.cellHeight - 1 - Math.floorDiv(row, width);
        }
        this.arrayIndex = cellIndex;
        return (NoiseChunk) (Object) this;
    }
}
