package com.itmecasey.anvil.memory;

/** A model bakery that can let go of the models it was made from. */
public interface LoadedModels {
    void anvil$drop();
}
