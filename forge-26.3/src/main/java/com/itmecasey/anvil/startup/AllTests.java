package com.itmecasey.anvil.startup;

import java.util.List;
import java.util.function.Predicate;

/** True when every part is; the original predicate still gives the answer when it is asked directly. */
public record AllTests<S>(List<PropertyTest<S>> parts, Predicate<S> whole) implements Predicate<S> {
    @Override
    public boolean test(S state) {
        return this.whole.test(state);
    }
}
