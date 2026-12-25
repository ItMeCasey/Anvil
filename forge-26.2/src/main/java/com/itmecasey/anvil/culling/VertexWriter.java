package com.itmecasey.anvil.culling;

import java.nio.ByteBuffer;

/** BufferBuilder: several vertices written straight into its memory, with one request for room. */
public interface VertexWriter {
    boolean anvil$hasView();

    /** Whether whole boxes of mob models can be written: the game's own entity format, and no shader pack that adds to it. */
    boolean anvil$takesBoxes();

    /** Room for this many vertices, counted as written: where they start in the view. */
    int anvil$reserve(int count);

    ByteBuffer anvil$view();
}
