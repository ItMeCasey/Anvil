package com.itmecasey.anvil.worldgen;

/** Where a NoiseChunk is inside its current cell, for its interpolators. */
public interface CellCursor {
    int anvil$cellWidth();

    int anvil$cellHeight();

    /** Whether a whole cell is being filled for this reader. */
    boolean anvil$fillsCell(Object provider);

    /** Leaves the position where the game's own loop over the cell ends. */
    void anvil$endCell(int length);

    double anvil$factorX();

    double anvil$factorY();

    double anvil$factorZ();

    /** Changes with every step in x or y. */
    int anvil$stepX();
}
