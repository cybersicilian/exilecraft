import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Weave the installed handler, substituting a plain parent and no game types after weaving. */
public final class CheckMaterialModels extends ClassLoader {
    private static final String NAME = "slimeknights.tconstruct.library.client.model.tools.MaterialModel$MaterialOverrideHandler";

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("materials.json");
        var node = new ClassNode();
        try (var in = getSystemResourceAsStream(NAME.replace('.', '/') + ".class")) {
            new ClassReader(transformer.transformClassBytes(NAME, NAME, in.readAllBytes())).accept(node, 0);
        }
        var ctor = node.methods.stream().filter(m -> m.name.equals("<init>")).findFirst().orElseThrow();
        var hook = node.methods.stream().filter(m -> m.name.contains("exile$limitMaterialModels")).findFirst().orElseThrow();
        int calls = 0;
        for (var op : ctor.instructions) if (op instanceof MethodInsnNode i && i.name.equals(hook.name)) calls++;
        assert calls == 1;
        var resolve = node.methods.stream().filter(m -> m.name.equals("resolve")).findFirst().orElseThrow();
        int computes = 0;
        for (var op : resolve.instructions) if (op instanceof MethodInsnNode i && i.name.equals("computeIfAbsent")) computes++;
        assert computes == 1;
        node.superName = "java/lang/Object";
        node.nestHostClass = null;
        node.innerClasses.clear();
        node.methods.removeIf(m -> m != hook);
        node.fields.removeIf(f -> !f.name.equals("cache"));
        var init = node.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitVarInsn(ALOAD, 0);
        init.visitMethodInsn(INVOKESPECIAL, node.superName, "<init>", "()V", false);
        init.visitVarInsn(ALOAD, 0);
        init.visitTypeInsn(NEW, "java/util/concurrent/ConcurrentHashMap");
        init.visitInsn(DUP);
        init.visitMethodInsn(INVOKESPECIAL, "java/util/concurrent/ConcurrentHashMap", "<init>", "()V", false);
        init.visitFieldInsn(PUTFIELD, node.name, "cache", "Ljava/util/Map;");
        init.visitVarInsn(ALOAD, 0);
        init.visitInsn(ACONST_NULL);
        init.visitMethodInsn(INVOKESPECIAL, node.name, hook.name, hook.desc, false);
        init.visitInsn(RETURN);
        init.visitMaxs(3, 1);
        var out = new ClassWriter(0);
        node.accept(out);
        var bytes = out.toByteArray();
        var type = new CheckMaterialModels().defineClass(NAME, bytes, 0, bytes.length);
        var constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        var field = type.getDeclaredField("cache");
        field.setAccessible(true);
        var cache = (Map<String, String>) field.get(constructor.newInstance());
        var ids = new TreeSet<String>();
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.filter(p -> p.getFileName().toString().startsWith("NeoTinkers-")
                    || p.endsWith("exile_tinkers.jar")).toList()) {
                try (var zip = new ZipFile(path.toFile())) {
                    zip.stream().map(e -> e.getName()).filter(n -> n.matches("data/[^/]+/tinkering/materials/definition/.+\\.json"))
                            .forEach(ids::add);
                }
            }
        }
        assert ids.size() > 64;
        var held = new ArrayList<String>();
        int misses = 0;
        for (int pass = 0; pass < 2; pass++) for (var id : ids) {
            if (!cache.containsKey(id)) misses++;
            String value = cache.computeIfAbsent(id, String::new);
            assert value.equals(id);
            held.add(value);
        }
        assert misses == ids.size();
        for (int i = 0; i < ids.size(); i++) assert held.get(i) == held.get(i + ids.size());
        held.clear();
        System.gc();
        long retained = ids.stream().filter(cache::containsKey).count();
        assert retained >= 64 && retained <= 65 : retained;
        String oldest = ids.first();
        assert cache.computeIfAbsent(oldest, String::new).equals(oldest);
        var last = cache.get(ids.last());
        assert last != null && cache.computeIfAbsent(ids.last(), key -> { throw new AssertionError(); }) == last;
        var reload = (Map<String, String>) field.get(constructor.newInstance());
        assert reload.isEmpty();
        try (var pool = Executors.newFixedThreadPool(4)) {
            var jobs = new ArrayList<Future<String>>();
            for (int i = 0; i < 32; i++) jobs.add(pool.submit(() -> reload.computeIfAbsent(ids.first(), String::new)));
            for (var job : jobs) assert job.get() == reload.get(ids.first());
        }
        System.out.printf("%d material definitions, two complete cycles, %d bakes vs %d stock, %d retained per part%n",
                ids.size(), misses, ids.size(), retained);
    }
}
