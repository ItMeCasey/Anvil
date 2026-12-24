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

    /** The others are copied with it: classes that use each other's protected parts. */
    static Class<?> load(Class<?> type, Class<?>... others) throws ClassNotFoundException {
        List<String> names = java.util.stream.Stream.concat(java.util.stream.Stream.of(type), java.util.Arrays.stream(others)).map(Class::getName).toList();
        return new Unmixed(type.getClassLoader(), names).loadClass(type.getName());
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
            // The copy is in another package for the JVM, so the one protected field it reads is read through its getter.
            var reader = new org.objectweb.asm.ClassReader(in.readAllBytes());
            var writer = new org.objectweb.asm.ClassWriter(0);
            reader.accept(new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9, writer) {
                @Override
                public org.objectweb.asm.MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                    return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9, super.visitMethod(access, method, descriptor, signature, exceptions)) {
                        @Override
                        public void visitFieldInsn(int opcode, String owner, String field, String type) {
                            if (opcode == org.objectweb.asm.Opcodes.GETFIELD && field.equals("random") && owner.endsWith("Level")) {
                                super.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKEVIRTUAL, owner, "getRandom", "()" + type, false);
                            } else {
                                super.visitFieldInsn(opcode, owner, field, type);
                            }
                        }
                    };
                }
            }, 0);
            byte[] bytes = writer.toByteArray();
            return defineClass(name, bytes, 0, bytes.length);
        } catch (IOException | NullPointerException e) {
            throw new ClassNotFoundException(name, e);
        }
    }
}
