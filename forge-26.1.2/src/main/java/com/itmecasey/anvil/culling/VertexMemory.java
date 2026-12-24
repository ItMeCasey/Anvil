package com.itmecasey.anvil.culling;

import java.nio.ByteBuffer;
import org.jspecify.annotations.Nullable;

/** ByteBufferBuilder: its memory as one buffer. The library's own writes look up the memory and its access rights again for every number. */
public interface VertexMemory {
    /** Changes when the memory moves; null while it is larger than a buffer can be. */
    @Nullable ByteBuffer anvil$memory();

    /** The address of the first byte. */
    long anvil$start();
}
