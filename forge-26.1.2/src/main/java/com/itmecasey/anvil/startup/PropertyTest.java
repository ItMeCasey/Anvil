package com.itmecasey.anvil.startup;

import java.util.function.Predicate;
import net.minecraft.world.level.block.state.properties.Property;

/** One condition of a multipart model part, together with the only property it looks at. */
public record PropertyTest<S>(Property<?> property, Predicate<S> test) implements Predicate<S> {
    @Override
    public boolean test(S state) {
        return this.test.test(state);
    }
}
