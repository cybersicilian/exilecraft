import com.cybersicilian.exile_core.compat.DeferredScreens.NeoForge;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;
import static org.objectweb.asm.Opcodes.*;

/** Exercise installed constructor linkage, without initializing mod registries or creating GUIs. */
public final class CheckMenuScreens extends ClassLoader {
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.registry.MenuScreensMixin";
    private static final String FLAG = "exilecraft.experiment.menuScreens";
    private static final String EVENT = "net/neoforged/neoforge/client/event/RegisterMenuScreensEvent";
    private static final String FACTORY = "Lnet/minecraft/client/gui/screens/MenuScreens$ScreenConstructor;";
    private static final String PREFIX = "exile$linkScreen$";
    private static final List<ScreenConstructor<?, ?>> registered = new ArrayList<>();
    private static final Set<String> EAGER = Set.of(
            "com/brandon3055/draconicevolution/client/gui/GeneratorGui$Screen",
            "com/aetherteam/aether/client/gui/screen/inventory/AetherAccessoriesScreen");
    private static final List<ScreenConstructor<?, ?>> eager = new ArrayList<>();
    public static void retain(ScreenConstructor<?, ?> constructor) {
        eager.add(constructor);
    }

    private static final List<Object> linked = new ArrayList<>();
    private static final List<String> expected = new ArrayList<>();

    public static void register(ScreenConstructor<?, ?> constructor) {
        registered.add(constructor);
    }

    public static void link(Object constructor, String target) {
        assert constructor instanceof ScreenConstructor<?, ?>;
        assert target.equals(expected.get(linked.size() % expected.size())) : target;
        linked.add(constructor);
    }

    private static void install(String id, String version) {
        LoadingModList.installed.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, version))));
    }

    private static void setup(List<String> rows, boolean patch) {
        LoadingModList.installed = new HashMap<>();
        var plugin = new CompatMixinPlugin();
        for (var row : rows) {
            var a = row.split("\t");
            String name = a[0].replace('/', '.'), id = a[1];
            System.clearProperty("exilecraft.experiment.shared");
            System.setProperty("exilecraft.compact", "true");
            System.setProperty(FLAG, "true");
            install("neoforge", "21.1.267");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(id, "0.0.0");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(id, a[2]);
            assert plugin.shouldApplyMixin(name, MIXIN) : row;
            assert !plugin.shouldApplyMixin(name + "Wrong", MIXIN);
            install("neoforge", "21.1.268");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install("neoforge", "21.1.267");
            System.setProperty("exilecraft.compact", "false");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            System.setProperty("exilecraft.experiment.shared", "true");
            assert plugin.shouldApplyMixin(name, MIXIN);
            System.clearProperty(FLAG);
            assert !plugin.shouldApplyMixin(name, MIXIN);
        }
        boolean compact = !Boolean.getBoolean("test.standard");
        System.setProperty("exilecraft.compact", Boolean.toString(compact));
        System.setProperty("exilecraft.experiment.shared", Boolean.toString(!compact));
        System.setProperty(FLAG, Boolean.toString(patch));
    }

    private static boolean register(AbstractInsnNode op) {
        return op instanceof MethodInsnNode call && call.owner.equals(EVENT) && call.name.equals("register");
    }

    private static ClassNode node(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        return node;
    }

    private static List<InvokeDynamicInsnNode> constructors(ClassNode node) {
        var sites = new ArrayList<InvokeDynamicInsnNode>();
        for (var m : node.methods) for (var op : m.instructions)
            if (op instanceof InvokeDynamicInsnNode site && register(op.getNext())
                    && site.bsmArgs[1] instanceof Handle h && h.getTag() == H_NEWINVOKESPECIAL) sites.add(site);
        return sites;
    }

    private static List<InvokeDynamicInsnNode> deferred(ClassNode node) {
        var result = constructors(node);
        result.removeIf(s -> EAGER.contains(((Handle) s.bsmArgs[1]).getOwner()));
        return result;
    }

    private static void guards(byte[] bytes) {
        for (int i = 0; i < 5; i++) {
            var node = node(bytes);
            var sites = constructors(node);
            var last = sites.getLast();
            switch (i) {
                case 0 -> last.name = "different";
                case 1 -> last.bsmArgs[2] = Type.getMethodType("()V");
                case 2 -> ((MethodInsnNode) last.getNext()).desc = "()V";
                case 3 -> last.desc = "(I)" + FACTORY;
                case 4 -> node.name += "Other";
            }
            int count = node.methods.size();
            assert !NeoForge.apply(node);
            assert count == node.methods.size() && constructors(node).equals(sites);
        }
    }

    private static String registrationTrace(ClassNode node) {
        var trace = new Textifier();
        for (var m : node.methods) if (m.desc.equals("(L" + EVENT + ";)V")) {
            trace.visitMethod(m.access, m.name, m.desc, null, null);
            m.instructions.accept(new TraceMethodVisitor(trace));
        }
        return trace.getText().toString();
    }

    // Restore only the index and factory instruction pair. All other instructions, including
    // registry key reads, conditional branches and custom factories, must match the pinned owner.
    private static void verifyRestored(byte[] original, byte[] transformed) {
        var before = new ClassNode();
        var after = new ClassNode();
        int options = ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES;
        new ClassReader(original).accept(before, options);
        new ClassReader(transformed).accept(after, options);
        var sites = deferred(before);
        for (var m : after.methods) for (var op : m.instructions.toArray())
            if (op instanceof MethodInsnNode call && call.name.equals(PREFIX + "select")) {
                var slot = (IntInsnNode) op.getPrevious();
                m.instructions.remove(slot);
                m.instructions.set(op, sites.get(slot.operand).clone(null));
            }
        assert registrationTrace(before).equals(registrationTrace(after)) : before.name;
    }

    private static void add(MethodNode start) {
        start.visitMethodInsn(INVOKESTATIC, "CheckMenuScreens", "register", "(" + FACTORY + ")V", false);
    }

    private static byte[] isolate(ClassNode source, ClassNode woven, boolean patch, int count) throws Exception {
        assert constructors(source).size() == count : source.name;
        var sites = deferred(source);
        for (var site : sites) expected.add(((Handle) site.bsmArgs[1]).getOwner());
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21, ACC_PUBLIC, source.name, null, "java/lang/Object", null);
        var start = new MethodNode(ACC_STATIC, "<clinit>", "()V", null, null);
        int index = 0, cases = 0, helpers = 0;
        for (var m : woven.methods) {
            if (m.desc.equals("(L" + EVENT + ";)V") || m.name.startsWith(PREFIX))
                new Analyzer<>(new BasicVerifier()).analyze(woven.name, m);
            if (!m.name.startsWith(PREFIX)) {
                // Keep only the factory expressions from the real registration method.
                for (var op : m.instructions) {
                    if (!register(op)) continue;
                    var prev = op.getPrevious();
                    if (prev instanceof MethodInsnNode call && call.name.equals(PREFIX + "select")) {
                        assert patch && call.owner.equals(woven.name);
                        var selector = (IntInsnNode) prev.getPrevious();
                        assert selector.operand == index++;
                        start.instructions.add(selector.clone(null));
                        start.instructions.add(call.clone(null));
                        add(start);
                    } else if (prev instanceof InvokeDynamicInsnNode site && site.bsmArgs[1] instanceof Handle ctor
                            && ctor.getTag() == H_NEWINVOKESPECIAL) {
                        start.instructions.add(site.clone(null));
                        if (EAGER.contains(ctor.getOwner()))
                            start.visitMethodInsn(INVOKESTATIC, "CheckMenuScreens", "retain", "(" + FACTORY + ")V", false);
                        else {
                            assert !patch && Arrays.equals(site.bsmArgs, sites.get(index++).bsmArgs);
                            add(start);
                        }
                    }
                }
                continue;
            }
            helpers++;
            if (m.name.equals(PREFIX + "create")) {
                for (var op : m.instructions.toArray()) if (op instanceof InvokeDynamicInsnNode site) {
                    var original = sites.get(cases++);
                    assert Arrays.equals(original.bsmArgs, site.bsmArgs) && original.name.equals(site.name)
                            && original.desc.equals(site.desc) && original.bsm.equals(site.bsm);
                    var call = op.getNext();
                    for (int i = 1; i <= 3; i++, call = call.getNext())
                        assert call instanceof VarInsnNode v && v.getOpcode() == ALOAD && v.var == i;
                    assert call.getOpcode() == INVOKEINTERFACE;
                    // Stop after linking the real constructor, immediately before creating its GUI.
                    for (int i = 0; i < 3; i++) m.instructions.insertBefore(call, new InsnNode(POP));
                    String screen = ((Handle) site.bsmArgs[1]).getOwner();
                    m.instructions.insertBefore(call, new LdcInsnNode(screen));
                    m.instructions.insertBefore(call, new MethodInsnNode(INVOKESTATIC, "CheckMenuScreens", "link",
                            "(Ljava/lang/Object;Ljava/lang/String;)V", false));
                    m.instructions.set(call, new InsnNode(ACONST_NULL));
                }
            }
            m.accept(writer);
        }
        assert index == sites.size() && helpers == (patch ? 2 : 0) && cases == (patch ? index : 0) : source.name;
        start.visitInsn(RETURN);
        start.visitMaxs(1, 0);
        start.accept(writer);
        writer.visitEnd();
        return writer.toByteArray();
    }

    // Ice and Fire's DragonBaseEntity needs this precise public-f rule on both paths.
    private static void applyAccess() throws Exception {
        String type = "net/minecraft/world/entity/LivingEntity";
        String rule = "public-f " + type.replace('/', '.') + " getDimensions(Lnet/minecraft/world/entity/Pose;)"
                + "Lnet/minecraft/world/entity/EntityDimensions;";
        assert Files.readString(Path.of("access")).equals(rule);
        try (var in = getSystemResourceAsStream(type + ".class")) {
            var target = node(in.readAllBytes());
            var methods = target.methods.stream().filter(m -> rule.endsWith(" " + m.name + m.desc)).toList();
            assert methods.size() == 1 && methods.getFirst().access == (ACC_PUBLIC | ACC_FINAL);
            methods.getFirst().access = ACC_PUBLIC;
            var writer = new ClassWriter(0);
            target.accept(writer);
            var output = Path.of(type + ".class");
            Files.createDirectories(output.getParent());
            Files.write(output, writer.toByteArray());
        }
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("access")) {
            applyAccess();
            return;
        }
        boolean patch = args[0].equals("patch");
        var rows = Files.readAllLines(Path.of("targets"));
        setup(rows, patch);
        var t = OfflineMixin.start("screens.json");
        var files = new LinkedHashMap<String, byte[]>();
        var menus = new TreeSet<String>();
        for (var row : rows) {
            var a = row.split("\t");
            String owner = a[0].replace('/', '.');
            byte[] bytes;
            try (var in = getSystemResourceAsStream(a[0] + ".class")) { bytes = in.readAllBytes(); }
            guards(bytes);
            for (var site : constructors(node(bytes)))
                menus.add(Type.getArgumentTypes(((Handle) site.bsmArgs[1]).getDesc())[0].getClassName());
            var result = t.transformClassBytes(owner, owner, bytes);
            verifyRestored(bytes, result);
            var woven = node(result);
            if (patch) assert !NeoForge.apply(woven);
            files.put(owner, isolate(node(bytes), woven, patch, Integer.parseInt(a[3])));
        }
        Files.write(Path.of("targets-" + args[0]), expected);
        var loader = new CheckMenuScreens();
        assert menus.size() == 291;
        if (!Boolean.getBoolean("test.cold")) {
            var app = CheckMenuScreens.class.getClassLoader();
            Class.forName("net.minecraft.client.gui.screens.inventory.InventoryScreen", false, app).getDeclaredConstructors();
            for (String name : menus) Class.forName(name, false, app).getDeclaredConstructors();
            System.out.println("WARM " + menus.size());
        }
        var meta = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().equals("Metaspace"))
                .findFirst().orElseThrow();
        var classes = ManagementFactory.getClassLoadingMXBean();
        var clock = ManagementFactory.getThreadMXBean();
        assert clock.isCurrentThreadCpuTimeSupported();
        System.out.println("BEGIN");
        long before = meta.getUsage().getUsed(), loaded = classes.getTotalLoadedClassCount();
        long cpu = clock.getCurrentThreadCpuTime();
        for (var entry : files.entrySet()) {
            var bytes = entry.getValue();
            loader.defineClass(entry.getKey(), bytes, 0, bytes.length);
            Class.forName(entry.getKey(), true, loader);
        }
        long linkedAt = clock.getCurrentThreadCpuTime();
        long used = meta.getUsage().getUsed() - before, delta = classes.getTotalLoadedClassCount() - loaded;
        System.out.println("REGISTERED");
        int n = expected.size();
        assert eager.size() == 2 && n == 303 && files.size() == 23 && registered.size() == n && linked.isEmpty();
        long first = 0, worst = 0, sum = 0;
        long[] counts = new long[n];
        long[] delays = new long[n];
        if (patch) {
            for (int i = 0; i < n; i++) {
                long prior = classes.getTotalLoadedClassCount();
                long start = clock.getCurrentThreadCpuTime();
                registered.get(i).create(null, null, null);
                long elapsed = clock.getCurrentThreadCpuTime() - start;
                worst = Math.max(worst, elapsed);
                counts[i] = classes.getTotalLoadedClassCount() - prior;
                delays[i] = elapsed;
                sum += elapsed;
                if (i == 0) {
                    first = elapsed;
                    System.out.println("FIRST");
                }
            }
            for (var ctor : registered) ctor.create(null, null, null);
            assert linked.size() == 2 * n && linked.subList(0, n).equals(linked.subList(n, 2 * n));
        }
        System.out.println("END");
        long full = meta.getUsage().getUsed() - before;
        var kinds = new HashSet<Class<?>>();
        for (var ctor : registered) kinds.add(ctor.getClass());
        for (var ctor : eager) kinds.add(ctor.getClass());
        assert kinds.size() == (patch ? files.size() : n) + 2;
        for (int i = 0; i < n; i++)
            if (counts[i] > 10 || delays[i] > 5000000)
                System.out.println("HOT " + expected.get(i) + " classes=" + counts[i] + " cpuNs=" + delays[i]);
        Arrays.sort(delays);
        System.out.println(String.format(Locale.ROOT,
                "RESULT %s sites=%d factories=%d classes=%d meta=%d finalMeta=%d registerMs=%.2f firstMs=%.2f"
                + " medianMs=%.3f p95Ms=%.3f maxMs=%.2f totalMs=%.2f",
                args[0], n + eager.size(), kinds.size(), delta, used, full, (linkedAt - cpu) / 1e6, first / 1e6,
                delays[n / 2] / 1e6, delays[(int) Math.ceil(n * .95) - 1] / 1e6, worst / 1e6, sum / 1e6));
    }
}
