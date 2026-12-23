package com.itmecasey.anvil.forge.dev;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Loads a second copy of a game class from its original bytes, so results can be compared with the unchanged code. */
final class Unmixed extends ClassLoader {
    private final List<String> names;

    private Unmixed(ClassLoader parent, List<String> names) {
        super(parent);
        this.names = names;
    }

    static Class<?> load(Class<?> type) throws ClassNotFoundException {
        return new Unmixed(type.getClassLoader(), List.of(type.getName())).loadClass(type.getName());
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        boolean own = names.stream().anyMatch(outer -> name.equals(outer) || name.startsWith(outer + "$"));
        if (!own) {
            return super.loadClass(name, resolve);
        }
        Class<?> loaded = findLoadedClass(name);
        if (loaded != null) {
            return loaded;
        }
        try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
            byte[] bytes = in.readAllBytes();
            return defineClass(name, bytes, 0, bytes.length);
        } catch (IOException | NullPointerException e) {
            throw new ClassNotFoundException(name, e);
        }
    }
}
