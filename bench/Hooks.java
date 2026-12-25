import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;

/**
 * Which game methods under Anvil's mixins differ between two Minecraft versions.
 * java -cp ASM_JARS bench/Hooks.java CLASSES OLD.jar NEW.jar [-v]: CLASSES is build/sourceSets/main of the module that works on OLD; -v prints the methods.
 */
public final class Hooks {
    private static final String ROOT = "com/itmecasey/anvil/mixin/";

    public static void main(String[] args) throws Exception {
        boolean verbose = args.length > 3;
        Map<String, TreeSet<String>> report = new TreeMap<>();
        TreeSet<String> all = new TreeSet<>();
        List<Path> mixins;
        try (var walk = Files.walk(Path.of(args[0], ROOT))) {
            mixins = walk.filter(file -> file.toString().endsWith(".class")).toList();
        }
        try (ZipFile old = new ZipFile(args[1]); ZipFile now = new ZipFile(args[2])) {
            for (Path file : mixins) {
                ClassNode mixin = read(Files.newInputStream(file));
                String name = mixin.name.substring(ROOT.length());
                String owner = name.substring(0, name.lastIndexOf('/')).replace('/', '.');
                all.add(owner);
                TreeSet<String> notes = report.computeIfAbsent(owner, key -> new TreeSet<>());
                for (String target : targets(mixin)) {
                    ClassNode before = find(old, target);
                    ClassNode after = find(now, target);
                    String at = target.substring(target.lastIndexOf('/') + 1);
                    if (before == null) {
                        continue; // another mod's or the JDK's class
                    }
                    if (after == null) {
                        notes.add("GONE class " + target);
                        continue;
                    }
                    for (FieldNode field : mixin.fields) {
                        if (has(field.visibleAnnotations, field.invisibleAnnotations, "Shadow") && field(after, field.name, field.desc) == null) {
                            notes.add("GONE field " + at + "." + field.name + (field(after, field.name, null) == null ? "" : " (other type)"));
                        }
                    }
                    for (MethodNode method : mixin.methods) {
                        String read = accessed(method);
                        if (read != null && field(after, read, method.desc.startsWith("()") ? method.desc.substring(2) : null) == null) {
                            notes.add("GONE field " + at + "." + read);
                        }
                        for (String wanted : hooked(method)) {
                            for (MethodNode was : before.methods) {
                                if (matches(was, wanted)) {
                                    MethodNode is = method(after, was.name, was.desc);
                                    String label = at + "." + was.name + (is == null ? was.desc : "");
                                    if (is == null) {
                                        notes.add("GONE method " + label);
                                    } else if (!text(was).equals(text(is))) {
                                        notes.add("CHANGED " + label);
                                        if (verbose) {
                                            System.out.println("---- " + label + "\n< " + text(was).replace("\n", "\n< ") + "\n> " + text(is).replace("\n", "\n> "));
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        int same = 0;
        for (String owner : all) {
            if (report.get(owner).isEmpty()) {
                same++;
            } else {
                System.out.println(owner);
                report.get(owner).forEach(note -> System.out.println("    " + note));
            }
        }
        System.out.println(same + " of " + all.size() + " switches hook only unchanged methods");
    }

    private static List<String> targets(ClassNode mixin) {
        List<String> found = new ArrayList<>();
        for (AnnotationNode note : mixin.invisibleAnnotations == null ? List.<AnnotationNode>of() : mixin.invisibleAnnotations) {
            if (note.desc.endsWith("/Mixin;")) {
                for (int i = 0; i < note.values.size(); i += 2) {
                    if (note.values.get(i + 1) instanceof List<?> list && (note.values.get(i).equals("value") || note.values.get(i).equals("targets"))) {
                        list.forEach(value -> found.add(value instanceof Type type ? type.getInternalName() : value.toString().replace('.', '/')));
                    }
                }
            }
        }
        return found;
    }

    /** The target methods of an injector, overwrite, shadow or invoker. */
    private static List<String> hooked(MethodNode method) {
        List<String> found = new ArrayList<>();
        List<AnnotationNode> notes = new ArrayList<>();
        if (method.visibleAnnotations != null) notes.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null) notes.addAll(method.invisibleAnnotations);
        for (AnnotationNode note : notes) {
            if (note.desc.endsWith("/Overwrite;") || note.desc.endsWith("/Shadow;")) {
                found.add(method.name + method.desc);
            }
            for (int i = 0; note.values != null && i < note.values.size(); i += 2) {
                if (note.values.get(i).equals("method") && note.values.get(i + 1) instanceof List<?> list) {
                    list.forEach(value -> found.add(value.toString()));
                }
                if (note.desc.endsWith("/Invoker;") && note.values.get(i).equals("value")) {
                    found.add(note.values.get(i + 1) + method.desc);
                }
            }
        }
        return found;
    }

    /** The field an accessor reads or writes, or null. */
    private static String accessed(MethodNode method) {
        for (AnnotationNode note : method.visibleAnnotations == null ? List.<AnnotationNode>of() : method.visibleAnnotations) {
            if (note.desc.endsWith("/Accessor;")) {
                return note.values.get(1).toString();
            }
        }
        return null;
    }

    private static boolean matches(MethodNode method, String wanted) {
        String plain = wanted.startsWith("L") && wanted.contains(";") && wanted.indexOf(';') < wanted.indexOf('(') ? wanted.substring(wanted.indexOf(';') + 1) : wanted;
        return plain.endsWith("*") ? method.name.startsWith(plain.substring(0, plain.length() - 1)) : plain.contains("(") ? (method.name + method.desc).equals(plain) : method.name.equals(plain);
    }

    private static boolean has(List<AnnotationNode> one, List<AnnotationNode> two, String name) {
        return one != null && one.stream().anyMatch(note -> note.desc.endsWith("/" + name + ";")) || two != null && two.stream().anyMatch(note -> note.desc.endsWith("/" + name + ";"));
    }

    private static MethodNode method(ClassNode type, String name, String desc) {
        return type.methods.stream().filter(method -> method.name.equals(name) && method.desc.equals(desc)).findFirst().orElse(null);
    }

    private static FieldNode field(ClassNode type, String name, String desc) {
        return type.fields.stream().filter(field -> field.name.equals(name) && (desc == null || field.desc.equals(desc))).findFirst().orElse(null);
    }

    private static String text(MethodNode method) {
        Textifier printer = new Textifier();
        method.instructions.resetLabels();
        method.accept(new TraceMethodVisitor(printer));
        StringWriter out = new StringWriter();
        printer.print(new PrintWriter(out, true));
        return out.toString().replaceAll("(?m)^\\s*(LINENUMBER|LOCALVARIABLE|MAXSTACK|MAXLOCALS|//|@).*\\R", "").replaceAll("lambda\\$(\\w+)\\$\\d+", "lambda\\$$1");
    }

    private static ClassNode find(ZipFile jar, String name) throws Exception {
        var entry = jar.getEntry(name + ".class");
        return entry == null ? null : read(jar.getInputStream(entry));
    }

    private static ClassNode read(InputStream in) throws Exception {
        try (in) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
