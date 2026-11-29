import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Finds mixins in two groups of mod jars that will clash when both are loaded: an {@code @Overwrite} in one group of a
 * method the other group injects into or overwrites too, and two {@code @Redirect}s (or a redirect and a wrap) of the
 * same call in the same method. Mixin refuses an injection into a method another mixin merged at the same or higher
 * priority, and two redirects of one call cannot both apply, so these crash at class load (often only on the client,
 * where more classes load at start-up).
 *
 * <p>Usage: {@code java -cp asm.jar MixinClash.java groupA.jar[,more.jar] groupB.jar[,more.jar]}. Nested jar-in-jar
 * jars are scanned too. Output: one line per clash, then every method both groups touch.
 */
public final class MixinClash {
    record Hook(String jar, String side, String mixin, int priority, String target, String kind, String method, String at, int require) {
        String describe() {
            return "%s %s [%s, %s, priority %d%s] %s%s".formatted(kind, method, mixin, side, priority,
                    require < 0 ? "" : ", require " + require, jar, at.isEmpty() ? "" : " at " + at);
        }
    }

    private static final Pattern ARRAY = Pattern.compile("\"(mixins|client|server)\"\\s*:\\s*\\[([^\\]]*)]");
    private static final Pattern PACKAGE = Pattern.compile("\"package\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern STRING = Pattern.compile("\"([^\"]+)\"");
    private static final Set<String> INJECTORS = Set.of("Inject", "Redirect", "WrapOperation", "ModifyArg", "ModifyArgs",
            "ModifyVariable", "ModifyConstant", "ModifyExpressionValue", "ModifyReturnValue", "WrapWithCondition", "WrapMethod");

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: MixinClash groupA.jar[,more] groupB.jar[,more]");
            System.exit(2);
        }
        List<Hook> a = scanGroup(args[0]);
        List<Hook> b = scanGroup(args[1]);
        System.out.printf("group A: %d hooks, group B: %d hooks%n", a.size(), b.size());
        Map<String, List<Hook>> byMethodA = byMethod(a);
        Map<String, List<Hook>> byMethodB = byMethod(b);
        Set<String> shared = new TreeSet<>(byMethodA.keySet());
        shared.retainAll(byMethodB.keySet());
        List<String> clashes = new ArrayList<>();
        for (String key : shared) {
            for (Hook x : byMethodA.get(key)) {
                for (Hook y : byMethodB.get(key)) {
                    String why = clash(x, y);
                    if (why != null) {
                        clashes.add("CLASH " + key + ": " + why + "\n    A: " + x.describe() + "\n    B: " + y.describe());
                    }
                }
            }
        }
        System.out.println("\n== Clashes (" + clashes.size() + ") ==");
        clashes.forEach(System.out::println);
        System.out.println("\n== Methods both groups touch (" + shared.size() + ") ==");
        for (String key : shared) {
            System.out.println(key);
            byMethodA.get(key).forEach(h -> System.out.println("    A: " + h.describe()));
            byMethodB.get(key).forEach(h -> System.out.println("    B: " + h.describe()));
        }
    }

    /** Why two hooks on one method cannot both apply, or null when they can. */
    private static String clash(Hook x, Hook y) {
        String why = rawClash(x, y);
        // An injector with require = 0 is skipped quietly when its target is gone, so a crash becomes a lost hook.
        return why != null && why.startsWith("CRASH") && (x.require == 0 || y.require == 0) ? "LOST (require 0)" + why.substring(5) : why;
    }

    private static String rawClash(Hook x, Hook y) {
        boolean xo = x.kind.equals("Overwrite");
        boolean yo = y.kind.equals("Overwrite");
        if (xo && yo) {
            return "LOST: both overwrite it; the higher priority applies last and the other body is discarded";
        }
        if (xo || yo) {
            Hook over = xo ? x : y;
            Hook inj = xo ? y : x;
            if (inj.priority == over.priority) {
                return "CRASH: injection into an overwrite at the same priority (Mixin refuses it when the overwrite applies first)";
            }
            if (inj.priority < over.priority) {
                return "LOST: the injection applies first and the later overwrite discards it";
            }
            return null;
        }
        boolean redirect = x.kind.equals("Redirect") || y.kind.equals("Redirect");
        boolean sameCall = !x.at.isEmpty() && x.at.equals(y.at);
        if (redirect && sameCall) {
            boolean bothReplace = !x.kind.equals("Inject") && !y.kind.equals("Inject");
            // Mixin applies redirects after plain injections into the same call, so redirect vs @Inject usually composes.
            return (bothReplace ? "CRASH" : "CHECK") + ": both target the same call (" + x.kind + " vs " + y.kind
                    + "); the one applied second may lose its target";
        }
        return null;
    }

    private static Map<String, List<Hook>> byMethod(List<Hook> hooks) {
        Map<String, List<Hook>> map = new LinkedHashMap<>();
        for (Hook h : hooks) {
            map.computeIfAbsent(h.target + "::" + h.method, k -> new ArrayList<>()).add(h);
        }
        return map;
    }

    private static List<Hook> scanGroup(String jars) throws IOException {
        List<Hook> hooks = new ArrayList<>();
        for (String jar : jars.split(",")) {
            Path path = Path.of(jar);
            try (InputStream in = Files.newInputStream(path)) {
                scanJar(path.getFileName().toString(), in.readAllBytes(), hooks);
            }
        }
        return hooks;
    }

    private static void scanJar(String name, byte[] bytes, List<Hook> hooks) throws IOException {
        Map<String, byte[]> classes = new HashMap<>();
        Map<String, String> sides = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                String entry = e.getName();
                if (entry.endsWith(".class")) {
                    classes.put(entry.substring(0, entry.length() - 6).replace('/', '.'), zip.readAllBytes());
                } else if (entry.startsWith("META-INF/jarjar/") && entry.endsWith(".jar")) {
                    scanJar(entry.substring(entry.lastIndexOf('/') + 1), zip.readAllBytes(), hooks);
                } else if (entry.endsWith(".json") && !entry.contains("/")) {
                    readConfig(new String(zip.readAllBytes()), sides);
                }
            }
        }
        for (Map.Entry<String, String> mixin : sides.entrySet()) {
            byte[] cls = classes.get(mixin.getKey());
            if (cls != null) {
                scanClass(name, mixin.getValue(), cls, hooks);
            }
        }
    }

    /** Mixin class name to side ("common", "client", "server") from one mixin config. */
    private static void readConfig(String json, Map<String, String> sides) {
        Matcher pkg = PACKAGE.matcher(json);
        if (!pkg.find()) {
            return;
        }
        Matcher array = ARRAY.matcher(json);
        while (array.find()) {
            String side = array.group(1).equals("mixins") ? "common" : array.group(1);
            Matcher s = STRING.matcher(array.group(2));
            while (s.find()) {
                sides.put(pkg.group(1) + "." + s.group(1), side);
            }
        }
    }

    private static void scanClass(String jar, String side, byte[] bytes, List<Hook> hooks) {
        Map<String, Object> mixinAnn = new HashMap<>();
        List<Object[]> methods = new ArrayList<>();
        String[] className = new String[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int v, int acc, String n, String sig, String sup, String[] itf) {
                className[0] = n.replace('/', '.');
            }

            @Override
            public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                return desc.equals("Lorg/spongepowered/asm/mixin/Mixin;") ? new Collector(mixinAnn) : null;
            }

            @Override
            public MethodVisitor visitMethod(int acc, String mName, String mDesc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                        String simple = desc.substring(desc.lastIndexOf('/') + 1, desc.length() - 1);
                        if (simple.equals("Overwrite") || INJECTORS.contains(simple)) {
                            Map<String, Object> values = new HashMap<>();
                            methods.add(new Object[] {simple, mName, values});
                            return new Collector(values);
                        }
                        return null;
                    }
                };
            }
        }, ClassReader.SKIP_CODE);
        int priority = mixinAnn.get("priority") instanceof Integer p ? p : 1000;
        List<String> targets = new ArrayList<>();
        for (Object t : list(mixinAnn.get("value"))) {
            targets.add(((Type) t).getClassName());
        }
        for (Object t : list(mixinAnn.get("targets"))) {
            targets.add(((String) t).replace('/', '.'));
        }
        for (Object[] m : methods) {
            String kind = (String) m[0];
            @SuppressWarnings("unchecked") Map<String, Object> values = (Map<String, Object>) m[2];
            List<String> selectors = new ArrayList<>();
            if (kind.equals("Overwrite")) {
                selectors.add((String) m[1]);
            } else {
                list(values.get("method")).forEach(s -> selectors.add(methodName((String) s)));
            }
            String at = atTarget(values.get("at"));
            int require = values.get("require") instanceof Integer r ? r : -1;
            for (String target : targets) {
                for (String method : selectors) {
                    hooks.add(new Hook(jar, side, className[0], priority, target, kind, method, at, require));
                }
            }
        }
    }

    /** The bare method name of a selector such as {@code foo(I)V} or {@code Lcls;foo(I)V}. */
    private static String methodName(String selector) {
        String s = selector.contains(";") && selector.indexOf(';') < selector.indexOf('(') ? selector.substring(selector.indexOf(';') + 1) : selector;
        int paren = s.indexOf('(');
        return paren < 0 ? s : s.substring(0, paren);
    }

    @SuppressWarnings("unchecked")
    private static String atTarget(Object at) {
        for (Object a : list(at)) {
            if (a instanceof Map<?, ?> map && map.get("target") instanceof String t) {
                return map.get("value") + " " + t;
            }
        }
        return "";
    }

    private static List<Object> list(Object o) {
        if (o == null) {
            return List.of();
        }
        if (o instanceof List<?> l) {
            return new ArrayList<>(l);
        }
        return List.of(o);
    }

    /** Collects an annotation's values: arrays as lists, nested annotations as maps. */
    private static final class Collector extends AnnotationVisitor {
        private final Map<String, Object> into;
        private final List<Object> array;

        Collector(Map<String, Object> into) {
            super(Opcodes.ASM9);
            this.into = into;
            this.array = null;
        }

        Collector(List<Object> array) {
            super(Opcodes.ASM9);
            this.into = null;
            this.array = array;
        }

        private void put(String name, Object value) {
            if (array != null) {
                array.add(value);
            } else {
                into.put(name, value);
            }
        }

        @Override
        public void visit(String name, Object value) {
            put(name, value);
        }

        @Override
        public void visitEnum(String name, String desc, String value) {
            put(name, value);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String desc) {
            Map<String, Object> nested = new HashMap<>();
            put(name, nested);
            return new Collector(nested);
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            List<Object> values = new ArrayList<>();
            put(name, values);
            return new Collector(values);
        }
    }
}
