import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import org.objectweb.asm.ClassWriter;
import static org.objectweb.asm.Opcodes.*;

/** Execute the extracted factory expressions a second time with inert, instrumented constructors. */
public final class Dispatch extends ClassLoader {
    private static final String BASE = CheckBlocks.BASE;
    private static final String FACTORY = CheckBlocks.INTERFACE;
    private static final String POS = CheckBlocks.POS;
    private static final String STATE = CheckBlocks.STATE;
    private static final String ARGS = "(L" + POS + ";L" + STATE + ";)";
    private static final IllegalStateException ERROR = new IllegalStateException();
    private static Object pos, state, last;
    private static int calls;
    private static boolean fail;

    public static void observe(Object entity, Object p, Object s) {
        calls++;
        assert pos == p && state == s && entity != last;
        last = entity;
        if (fail) throw ERROR;
    }

    private Class<?> stub(String name, boolean target) {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        if (name.equals(FACTORY)) {
            writer.visit(V21, ACC_PUBLIC | ACC_ABSTRACT | ACC_INTERFACE, name, null, "java/lang/Object", null);
            writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, CheckBlocks.METHOD, ARGS + "L" + BASE + ";", null, null).visitEnd();
        } else {
            String parent = target ? BASE : "java/lang/Object";
            writer.visit(V21, ACC_PUBLIC, name, null, parent, null);
            if (name.equals(CheckBlocks.CUSTOM)) {
                var loader=writer.visitMethod(ACC_PUBLIC | ACC_STATIC, "defaultDeserialize", ARGS+"L"+name+";", null, null);
                loader.visitCode();
                loader.visitInsn(ACONST_NULL);
                loader.visitInsn(ARETURN);
                loader.visitMaxs(0,0);
                loader.visitEnd();
            }
            var m = writer.visitMethod(ACC_PUBLIC, "<init>", target ? ARGS + "V" : "()V", null, null);
            m.visitCode();
            m.visitVarInsn(ALOAD, 0);
            m.visitMethodInsn(INVOKESPECIAL, parent, "<init>", "()V", false);
            if (target) {
                for (int i = 0; i < 3; i++) m.visitVarInsn(ALOAD, i);
                m.visitMethodInsn(INVOKESTATIC, "Dispatch", "observe",
                        "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V", false);
            }
            m.visitInsn(RETURN);
            m.visitMaxs(0, 0);
            m.visitEnd();
        }
        writer.visitEnd();
        byte[] body = writer.toByteArray();
        return defineClass(name.replace('/', '.'), body, 0, body.length);
    }

    static void check(Map<String, byte[]> files, List<String> expected, List<Object> registered) throws Throwable {
        var loader = new Dispatch();
        var base = loader.stub(BASE, false);
        var p = loader.stub(POS, false);
        var s = loader.stub(STATE, false);
        var factory = loader.stub(FACTORY, false);
        if (CheckBlocks.CUSTOM != null) loader.stub(CheckBlocks.CUSTOM, true);
        var types = new ArrayList<Class<?>>();
        var stubs = new HashMap<String, Class<?>>();
        for (var name : expected) types.add(stubs.computeIfAbsent(name, k -> loader.stub(k, true)));
        int n = expected.size(), offset = registered.size();
        for (var entry : files.entrySet()) {
            byte[] body = entry.getValue();
            loader.defineClass(entry.getKey(), body, 0, body.length);
            Class.forName(entry.getKey(), true, loader);
        }
        var objects = registered.subList(offset, registered.size());
        var unique = Collections.newSetFromMap(new IdentityHashMap<>());
        unique.addAll(objects);
        assert calls == 0 && objects.size() == n && unique.size() == n;
        pos = p.getConstructor().newInstance();
        state = s.getConstructor().newInstance();
        var create = MethodHandles.publicLookup().findVirtual(factory, CheckBlocks.METHOD, MethodType.methodType(base, p, s))
                .asType(MethodType.genericMethodType(3));
        var clock = ManagementFactory.getThreadMXBean();
        var times = new long[32];
        var previous = new Object[n];
        for (int pass = 0; pass < times.length; pass++) {
            long start = clock.getCurrentThreadCpuTime();
            for (int i = 0; i < n; i++) {
                Object entity = create.invokeExact(objects.get(i), pos, state);
                assert entity == last && entity.getClass() == types.get(i) && entity != previous[i];
                previous[i] = entity;
            }
            times[pass] = clock.getCurrentThreadCpuTime() - start;
            assert calls == n * (pass + 1);
        }
        fail = true;
        for (var object : objects) {
            try {
                Object unexpected = create.invokeExact(object, pos, state);
                throw new AssertionError(unexpected);
            } catch (IllegalStateException e) {
                assert e == ERROR;
            }
        }
        assert calls == 33 * n;
        Arrays.sort(times, 2, times.length);
        System.out.println(String.format(Locale.ROOT,
                "DISPATCH calls=%d firstMs=%.3f secondMs=%.3f medianMs=%.3f maxMs=%.3f",
                calls, times[0]/1e6, times[1]/1e6, (times[16]+times[17])/2e6, times[31]/1e6));
    }
}
