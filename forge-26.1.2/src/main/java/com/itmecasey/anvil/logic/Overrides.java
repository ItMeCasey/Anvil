package com.itmecasey.anvil.logic;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.jspecify.annotations.Nullable;

/** Which class a method comes from; one inherited from an interface counts as the asked class's own. Class.getMethod cannot be used: it loads the types of every method, and on a server the client's ones are missing. */
public final class Overrides {
    private Overrides() {
    }

    /** Null when it cannot be told, which callers treat as "a mod's own". */
    public static @Nullable Class<?> owner(Class<?> type, String name, Class<?> result, Class<?>... parameters) {
        try {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
            return lookup.revealDirect(lookup.findVirtual(type, name, MethodType.methodType(result, parameters))).getDeclaringClass();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}
