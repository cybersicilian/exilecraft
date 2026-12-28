import com.cybersicilian.exile_core.client.perf.ShapeCaches;
import java.lang.invoke.*;
import java.util.*;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;

/** Weave before replacing world-dependent construction. Keep the real cache layout and FerriteCore passes. */
public final class CheckShapeCaches extends ClassLoader {
    private static final String ROOT = "net.minecraft.world.level.block.state.";
    private static final String HOST = ROOT + "BlockBehaviour";
    private static final String BASE = HOST + "$BlockStateBase";
    private static final String CACHE = BASE + "$Cache";
    private static final String STATE = ROOT + "BlockState";
    private static final String POST = "malte0811.ferritecore.impl.BlockStateCacheImpl";
    private final IMixinTransformer transformer;
    private final boolean shared, extra;
    private final MethodHandle state, row, init, get, set;

    CheckShapeCaches(boolean shared, boolean extra) throws Exception {
        this.shared = shared;
        this.extra = extra;
        var configs = new ArrayList<>(List.of("modern.json", "copycats.json", "ferrite.json"));
        if (shared) configs.add("share.json");
        transformer = OfflineMixin.start(configs.toArray(String[]::new));
        var base = loadClass(BASE);
        var cache = loadClass(CACHE);
        var lookup = MethodHandles.privateLookupIn(base, MethodHandles.lookup());
        state = lookup.findConstructor(loadClass(STATE), MethodType.methodType(void.class));
        init = lookup.findVirtual(base, "initCache", MethodType.methodType(void.class));
        set = lookup.findSetter(base, "next", cache);
        get = lookup.findGetter(base, "cache", cache);
        row = lookup.findConstructor(cache, MethodType.methodType(void.class, boolean.class, boolean.class,
                int.class, VoxelShape[].class, VoxelShape.class, boolean.class, boolean[].class, boolean.class));
    }

    @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!name.equals(HOST) && !name.equals(BASE) && !name.equals(CACHE) && !name.equals(STATE) && !name.equals(POST))
            return super.loadClass(name, resolve);
        var existing = findLoadedClass(name);
        if (existing != null) return existing;
        try (var stream = getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            byte[] bytes = stream.readAllBytes();
            if (name.equals(BASE) || name.equals(CACHE)) bytes = transformer.transformClassBytes(name, name, bytes);
            if (!name.equals(POST)) bytes = fixture(name, bytes);
            return defineClass(name, bytes, 0, bytes.length);
        } catch (java.io.IOException ex) { throw new ClassNotFoundException(name, ex); }
    }

    private byte[] fixture(String name, byte[] data) {
        var n = new ClassNode();
        new ClassReader(data).accept(n, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        n.signature = null;
        n.superName = name.equals(STATE) ? BASE.replace('.', '/') : "java/lang/Object";
        n.access &= ~ACC_ABSTRACT;
        if (!name.equals(CACHE)) n.interfaces.clear();
        if (name.equals(BASE)) {
            n.fields.removeIf(f -> !f.name.equals("cache") && !f.name.contains("exile$shapeCaches"));
            n.visitField(ACC_PUBLIC, "next", "L" + CACHE.replace('.', '/') + ";", null, null);
            n.methods.removeIf(m -> !m.name.equals("initCache") && !m.name.contains("cacheStateHead")
                    && !m.name.contains("cacheStateTail") && !m.name.contains("exile$shareShapeCache"));
            var as = n.visitMethod(ACC_PUBLIC, "asState", "()L" + STATE.replace('.', '/') + ";", null, null);
            as.visitVarInsn(ALOAD, 0);
            as.visitTypeInsn(CHECKCAST, STATE.replace('.', '/'));
            as.visitInsn(ARETURN);
            var code = n.methods.stream().filter(m -> m.name.equals("initCache")).findFirst().orElseThrow().instructions;
            MethodInsnNode pre = null, post = null, hook = null;
            for (var i : code) if (i instanceof MethodInsnNode call) {
                if (call.name.contains("cacheStateHead")) pre = call;
                if (call.name.contains("cacheStateTail")) post = call;
                if (call.name.contains("exile$shareShapeCache")) hook = call;
            }
            assert pre != null && post != null && shared == (hook != null);
            if (shared) assert code.indexOf(post) < code.indexOf(hook) : "shared before FerriteCore writes";
            var last = post.getPrevious();
            while (!(last instanceof VarInsnNode v && v.var == 0 && v.getOpcode() == ALOAD)) last = last.getPrevious();
            while (pre.getNext() != last) code.remove(pre.getNext());
            var desc = "L" + CACHE.replace('.', '/') + ";";
            code.insertBefore(last, new VarInsnNode(ALOAD, 0));
            code.insertBefore(last, new VarInsnNode(ALOAD, 0));
            code.insertBefore(last, new FieldInsnNode(GETFIELD, n.name, "next", desc));
            code.insertBefore(last, new FieldInsnNode(PUTFIELD, n.name, "cache", desc));
        } else if (name.equals(CACHE)) {
            n.fields.removeIf(f -> (f.access & ACC_STATIC) != 0);
            assert n.fields.size() == 8 : n.fields;
            if (extra) n.visitField(ACC_PRIVATE, "otherMod", "I", null, null);
            n.methods.removeIf(m -> !m.name.startsWith("exile$") && !m.name.startsWith("get") && !m.name.startsWith("set"));
        } else {
            n.fields.clear();
            n.methods.clear();
        }
        var fields = name.equals(CACHE) ? n.fields.subList(0, 8) : List.<FieldNode>of();
        StringBuilder desc = new StringBuilder("(");
        for (var field : fields) desc.append(field.desc);
        var ctor = n.visitMethod(ACC_PUBLIC, "<init>", desc.append(")V").toString(), null, null);
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, n.superName, "<init>", "()V", false);
        int param = 1;
        for (var field : fields) {
            ctor.visitVarInsn(ALOAD, 0);
            ctor.visitVarInsn(Type.getType(field.desc).getOpcode(ILOAD), param++);
            ctor.visitFieldInsn(PUTFIELD, n.name, field.name, field.desc);
        }
        ctor.visitInsn(RETURN);
        var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        n.accept(writer);
        return writer.toByteArray();
    }

    private Object make(int flags) throws Throwable {
        var faces = (flags & 8) != 0 ? null : new VoxelShape[6];
        if (faces != null) {
            Arrays.fill(faces, Shapes.block());
            if ((flags & 16) != 0) faces[5] = Shapes.empty();
        }
        boolean[] sturdy = new boolean[18];
        sturdy[17] = (flags & 32) != 0;
        return row.invoke((flags & 1) != 0, (flags & 2) != 0, flags >> 8, faces,
                (flags & 4) == 0 ? Shapes.block() : Shapes.empty(), (flags & 64) != 0, sturdy, (flags & 128) != 0);
    }

    private Object apply(Object target, Object entry) throws Throwable {
        set.invoke(target, entry);
        init.invoke(target);
        set.invoke(target, (Object) null);
        return get.invoke(target);
    }

    private void check() throws Throwable {
        boolean enabled = shared && !extra;
        assert apply(state.invoke(), null) == null;
        for (int bit = 1; bit <= 32768; bit <<= 1) {
            var a = state.invoke();
            var b = state.invoke();
            var before = apply(a, make(0));
            assert (before == apply(b, make(0))) == enabled;
            var different = apply(b, make(bit));
            assert different != before : bit;
            if (shared) {
                var current = (ShapeCaches.Row) before;
                assert !current.exile$sameShape((ShapeCaches.Row) different);
                assert current.exile$sameShape((ShapeCaches.Row) make(0));
            }
            assert get.invoke(a) == before;
            assert (apply(state.invoke(), make(bit)) == get.invoke(b)) == enabled;
        }
        if (shared) {
            var original = (ShapeCaches.Row) make(0);
            var swapped = (ShapeCaches.Row) make(16);
            var sides = ((malte0811.ferritecore.ducks.BlockStateCacheAccess) swapped).getOcclusionShapes();
            sides[5] = Shapes.block();
            sides[0] = Shapes.empty();
            assert !swapped.exile$sameShape((ShapeCaches.Row) make(16));
            assert !original.exile$sameShape(swapped);
        }
        System.out.println("PASS post-write ordering, field differences, dynamic shapes and rebuilds");
    }

    private static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private void measure(int count, boolean unique) throws Throwable {
        Object[] states = new Object[count];
        for (int i = 0; i < count; i++) states[i] = state.invoke();
        for (int i = 0; i < 60000; i++) apply(state.invoke(), make(i & 15));
        // Deliberately vary the light integer beyond game bounds to keep every negative control unique.
        long start = used();
        long begin = System.nanoTime();
        for (int i = 0; i < count; i++) apply(states[i], make(unique ? i << 8 : i & 15));
        long elapsed = System.nanoTime() - begin;
        long bytes = used() - start;
        var distinct = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var s : states) distinct.add(get.invoke(s));
        System.out.printf("unique=%s states=%d records=%d retained=%.2f MiB init=%.1f ms%n",
                unique, count, distinct.size(), bytes / 1048576d, elapsed / 1e6);
        if (shared && !extra && !unique) assert distinct.size() >= 16 && distinct.size() < count / 100;
        else assert distinct.size() == count;
    }

    public static void main(String... args) throws Throwable {
        if (args[0].equals("accessors")) {
            var t = OfflineMixin.start("access.json");
            for (var shape : List.of("VoxelShape", "ArrayVoxelShape", "DiscreteVoxelShape", "BitSetDiscreteVoxelShape")) {
                var name = "net.minecraft.world.phys.shapes." + shape;
                var file = java.nio.file.Path.of(name.replace('.', '/') + ".class");
                try (var in = getSystemResourceAsStream(file.toString())) {
                    var bytes = t.transformClassBytes(name, name, in.readAllBytes());
                    java.nio.file.Files.createDirectories(file.getParent());
                    java.nio.file.Files.write(file, bytes);
                }
            }
            return;
        }
        var test = new CheckShapeCaches(!args[0].equals("stock"), args[0].equals("extra"));
        test.check();
        test.measure(Integer.parseInt(args[1]), false);
        test.measure(Integer.parseInt(args[1]), true);
    }
}
