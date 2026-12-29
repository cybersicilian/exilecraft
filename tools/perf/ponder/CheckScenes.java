import com.cybersicilian.exile_core.compat.RegistrySuppliers.Scenes;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.createmod.ponder.api.scene.*;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

/** Link actual scene owners without initializing them. Exercise dispatch against recording stand-ins separately. */
public final class CheckScenes extends ClassLoader {
    static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.registry.SceneSuppliersMixin";
    static final String FLAG = "exilecraft.experiment.sceneSuppliers";
    static final String SHARED = "exilecraft.experiment.shared";
    static final String BOARD = Type.getDescriptor(PonderStoryBoard.class);
    static final String SAM = Type.getMethodDescriptor(Type.VOID_TYPE, Type.getType(SceneBuilder.class),
            Type.getType(SceneBuildingUtil.class));
    static final String PREFIX = "exile$sceneFactory$";
    static final List<PonderStoryBoard> boards = new ArrayList<>();
    static final List<Handle> targets = new ArrayList<>();
    static final Map<String, byte[]> programs = new LinkedHashMap<>();
    public static void store(PonderStoryBoard board) { boards.add(board); }

    static void install(String id, String version) {
        LoadingModList.installed.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, version))));
    }

    static void configure(List<String> rows, boolean compact, boolean patch) {
        LoadingModList.installed = new HashMap<>();
        var plugin = new CompatMixinPlugin();
        for (var row : rows) {
            var a = row.split("\t");
            String name = a[0].replace('/', '.');
            install("neoforge", "21.1.267");
            install("ponder", "1.0.87+mc1.21.1");
            System.setProperty("exilecraft.compact", "true");
            System.clearProperty(SHARED);
            System.setProperty(FLAG, "true");
            LoadingModList.installed.remove(a[1]);
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(a[1], "0.0.0");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(a[1], a[2]);
            assert plugin.shouldApplyMixin(name, MIXIN) : row;
            assert !plugin.shouldApplyMixin(name + "Changed", MIXIN);
            install("ponder", "1.0.82+mc1.21.1");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install("ponder", "1.0.87+mc1.21.1");
            install("neoforge", "21.1.268");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install("neoforge", "21.1.267");
            System.setProperty("exilecraft.compact", "false");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            System.setProperty(SHARED, "true");
            assert plugin.shouldApplyMixin(name, MIXIN);
            System.clearProperty(FLAG);
            assert !plugin.shouldApplyMixin(name, MIXIN);
        }
        System.setProperty("exilecraft.compact", Boolean.toString(compact));
        System.setProperty(SHARED, Boolean.toString(!compact));
        System.setProperty(FLAG, Boolean.toString(patch));
    }

    static ClassNode parse(byte[] data) {
        var n = new ClassNode();
        new ClassReader(data).accept(n, ClassReader.EXPAND_FRAMES);
        return n;
    }

    static MethodNode register(ClassNode n) {
        return n.methods.stream().filter(m -> (m.name.equals("register") || m.name.equals("registerScenes"))
                && m.desc.equals("(Lnet/createmod/ponder/api/registration/PonderSceneRegistrationHelper;)V"))
                .findFirst().orElseThrow();
    }

    static boolean site(AbstractInsnNode op) {
        return op instanceof InvokeDynamicInsnNode s && s.desc.equals("()" + BOARD);
    }

    static void guards(byte[] data) {
        for (int i = 0; i < 6; i++) {
            var node = parse(data);
            var m = register(node);
            var ops = m.instructions;
            var s = (InvokeDynamicInsnNode) Arrays.stream(ops.toArray()).filter(CheckScenes::site).findFirst().orElseThrow();
            var h = (Handle) s.bsmArgs[1];
            switch (i) {
                case 0 -> ops.remove(s);
                case 1 -> s.bsmArgs[2] = Type.getMethodType("()V");
                case 2 -> s.bsmArgs[1] = new Handle(H_INVOKEVIRTUAL, h.getOwner(), h.getName(), SAM, false);
                case 3 -> s.bsmArgs[1] = new Handle(H_INVOKESTATIC, node.name, h.getName(), SAM, false);
                case 4 -> s.bsmArgs[1] = new Handle(H_INVOKESTATIC, h.getOwner(), h.getName(), "()V", false);
                case 5 -> s.name = "changed";
            }
            var before = ops.toArray();
            int count = node.methods.size();
            assert !Scenes.apply(node) && node.methods.size() == count && Arrays.equals(before, ops.toArray());
        }
    }

    // Extract only the factory expressions and generated methods. Resolve each original handle
    // in its caller's access context without executing arbitrary mod code.
    static void isolate(ClassNode original, ClassNode woven, int count, boolean patch) throws Exception {
        var source = register(original);
        var result = register(woven);
        new Analyzer<>(new BasicVerifier()).analyze(woven.name, result);
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21, ACC_PUBLIC, woven.name, null, "java/lang/Object", null);
        var start = writer.visitMethod(ACC_STATIC, "<clinit>", "()V", null, null);
        start.visitCode();
        var expected = new ArrayList<Handle>();
        for (var op : source.instructions) if (site(op)) expected.add((Handle) ((InvokeDynamicInsnNode) op).bsmArgs[1]);
        assert expected.size() == count;
        int found = 0;
        for (var op : result.instructions) {
            if (site(op)) {
                assert expected.get(found).equals(((InvokeDynamicInsnNode) op).bsmArgs[1]);
                op.accept(start);
            } else if (op instanceof MethodInsnNode call && call.name.startsWith(PREFIX + "select")) {
                assert patch;
                call.getPrevious().accept(start);
                call.accept(start);
            } else continue;
            start.visitMethodInsn(INVOKESTATIC, "CheckScenes", "store", "(" + BOARD + ")V", false);
            found++;
        }
        assert found == count;
        start.visitInsn(RETURN);
        start.visitMaxs(0, 0);
        start.visitEnd();
        for (var m : woven.methods) if (m.name.startsWith(PREFIX)) {
            new Analyzer<>(new BasicVerifier()).analyze(woven.name, m);
            m.accept(writer);
        }
        var resolve = writer.visitMethod(ACC_PUBLIC | ACC_STATIC, "resolve", "(I)Ljava/lang/invoke/MethodHandle;", null, null);
        resolve.visitCode();
        var cases = new Label[count];
        Arrays.setAll(cases, i -> new Label());
        resolve.visitVarInsn(ILOAD, 0);
        resolve.visitTableSwitchInsn(0, count - 1, cases[0], cases);
        for (int i = 0; i < count; i++) {
            resolve.visitLabel(cases[i]);
            resolve.visitFrame(F_SAME, 0, null, 0, null);
            resolve.visitLdcInsn(expected.get(i));
            resolve.visitInsn(ARETURN);
        }
        resolve.visitMaxs(0, 0);
        resolve.visitEnd();
        writer.visitEnd();
        targets.addAll(expected);
        programs.put(woven.name, writer.toByteArray());
        widths.add(count);
    }

    private static final List<Integer> widths = new ArrayList<>();
    Class<?> define(String name, byte[] bytes) {
        return defineClass(name.replace('/', '.'), bytes, 0, bytes.length);
    }

    List<MethodHandle> link() throws Exception {
        boards.clear();
        var probes = new ArrayList<MethodHandle>();
        for (var entry : programs.entrySet()) {
            var owner = define(entry.getKey(), entry.getValue());
            Class.forName(owner.getName(), true, this);
            probes.add(MethodHandles.publicLookup().findStatic(owner, "resolve",
                    MethodType.methodType(MethodHandle.class, int.class)));
        }
        assert boards.size() == targets.size();
        return probes;
    }

    public static void main(String[] args) throws Throwable {
        boolean patch = args[1].equals("patch");
        var rows = Files.readAllLines(Path.of("targets"));
        configure(rows, args[0].equals("compact"), patch);
        var transformer = OfflineMixin.start("scenes.json");
        for (var row : rows) {
            var a = row.split("\t");
            var owner = a[0].replace('/', '.');
            try (var stream = getSystemResourceAsStream(a[0] + ".class")) {
                byte[] bytes = stream.readAllBytes();
                guards(bytes);
                var woven = parse(transformer.transformClassBytes(owner, owner, bytes));
                if (patch) assert !Scenes.apply(woven);
                isolate(parse(bytes), woven, Integer.parseInt(a[3]), patch);
            }
        }
        var names = targets.stream().map(h -> h.getOwner().replace('/', '.')).distinct().toList();
        Files.write(Path.of("classes-" + args[1]), names);
        var meta = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().equals("Metaspace"))
                .findFirst().orElseThrow();
        var clock = ManagementFactory.getThreadMXBean();
        long[] costs = new long[targets.size()];
        var classes = new HashSet<Class<?>>();
        long before = meta.getUsage().getUsed();
        System.out.println("BEGIN");
        long start = clock.getCurrentThreadCpuTime();
        var probes = new CheckScenes().link();
        long cpu = clock.getCurrentThreadCpuTime() - start;
        for (var board : boards) classes.add(board.getClass());
        long delta = meta.getUsage().getUsed() - before;
        System.out.println("LINKED");
        int pos = 0;
        boolean reverse = !args[0].equals("compact");
        for (int row = 0; row < probes.size(); row++) {
            int i = reverse ? probes.size() - 1 - row : row;
            var probe = probes.get(i);
            for (int col = 0; col < widths.get(i); col++) {
                int j = reverse ? widths.get(i) - 1 - col : col;
                start = clock.getCurrentThreadCpuTime();
                var target = (MethodHandle) probe.invokeExact(j);
                long elapsed = clock.getCurrentThreadCpuTime() - start;
                costs[reverse ? costs.length - 1 - pos : pos] = elapsed;
                pos++;
                assert target.type().toMethodDescriptorString().equals(SAM);
            }
        }
        System.out.println("RESOLVED");
        long full = meta.getUsage().getUsed() - before;
        for (int i = 0; i < costs.length; i++) if (costs[i] >= 4_000_000) {
            System.out.println("RESULT slow " + i + " " + costs[i] + " " + targets.get(i).getOwner());
        }
        Arrays.sort(costs);
        System.out.println(String.format(Locale.ROOT, "RESULT %s %s sites=%d callbacks=%d owners=%d meta=%d full=%d register=%.3f resolve=%.3f p95=%.3f max=%.3f",
                args[0], args[1], pos, classes.size(), names.size(), delta, full, cpu/1e6,
                Arrays.stream(costs).sum()/1e6, costs[(costs.length * 95 - 1)/100]/1e6, costs[costs.length - 1]/1e6));
        assert classes.size() == (patch ? 31 : 395);
        dispatch();
    }

    private static SceneBuilder builder;
    private static SceneBuildingUtil util;
    private static final RuntimeException FAILURE = new IllegalStateException();
    private static int index, calls;
    private static boolean fail;

    public static void observe(SceneBuilder b, SceneBuildingUtil u, String id) {
        assert b == builder && u == util && targets.get(index).toString().equals(id);
        calls++;
        if (fail) throw FAILURE;
    }

    // Implement only Object construction. Scene code never uses real Minecraft objects in this check.
    private Object token(Class<?> type) throws Exception {
        var w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        String name = "Token" + type.getSimpleName();
        w.visit(V21, ACC_PUBLIC, name, null, "java/lang/Object", new String[]{Type.getInternalName(type)});
        var init = w.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(ALOAD, 0);
        init.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
        w.visitEnd();
        return define(name, w.toByteArray()).getConstructor().newInstance();
    }

    private void recordings() {
        var writers = new HashMap<String, ClassWriter>();
        for (var h : new LinkedHashSet<>(targets)) {
            var w = writers.computeIfAbsent(h.getOwner(), name -> {
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                writer.visit(V21, ACC_PUBLIC, name, null, "java/lang/Object", null);
                return writer;
            });
            var m = w.visitMethod(ACC_PUBLIC | ACC_STATIC, h.getName(), SAM, null, null);
            m.visitCode();
            m.visitVarInsn(ALOAD, 0);
            m.visitVarInsn(ALOAD, 1);
            m.visitLdcInsn(h.toString());
            m.visitMethodInsn(INVOKESTATIC, "CheckScenes", "observe", SAM.replace(")V", "Ljava/lang/String;)V"), false);
            m.visitInsn(RETURN);
            m.visitMaxs(0, 0);
            m.visitEnd();
        }
        writers.forEach((name, w) -> {
            w.visitEnd();
            define(name, w.toByteArray());
        });
    }

    static void dispatch() throws Throwable {
        var recorder = new CheckScenes();
        recorder.recordings();
        builder = (SceneBuilder) recorder.token(SceneBuilder.class);
        util = (SceneBuildingUtil) recorder.token(SceneBuildingUtil.class);
        recorder.link();
        assert calls == 0 && new HashSet<>(boards).size() == boards.size();
        var clock = ManagementFactory.getThreadMXBean();
        long[] times = new long[32];
        for (int pass = 0; pass < times.length; pass++) {
            long start = clock.getCurrentThreadCpuTime();
            for (int i = 0; i < boards.size(); i++) {
                index = (pass & 1) == 0 ? i : boards.size() - i - 1;
                boards.get(index).program(builder, util);
            }
            times[pass] = clock.getCurrentThreadCpuTime() - start;
            assert calls == (pass + 1) * boards.size();
        }
        fail = true;
        for (index = 0; index < boards.size(); index++) {
            try {
                boards.get(index).program(builder, util);
                throw new AssertionError();
            } catch (RuntimeException e) {
                assert e == FAILURE;
            }
        }
        assert calls == 33 * boards.size();
        Arrays.sort(times, 8, times.length);
        System.out.println(String.format(Locale.ROOT, "RESULT dispatch calls=%d first=%.3f hot=%.3f", calls, times[0]/1e6, times[20]/1e6));
    }
}
