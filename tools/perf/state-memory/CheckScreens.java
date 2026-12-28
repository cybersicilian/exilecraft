import com.cybersicilian.exile_core.compat.DeferredScreens;
import dev.architectury.registry.menu.MenuRegistry.ScreenFactory;
import java.lang.management.ManagementFactory;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Keep pinned handler and screen linkage. Replace registry writes and stop before constructing actual GUIs. */
public final class CheckScreens extends ClassLoader {
    static final String NAME = "rearth.oritech.client.init.ModScreens";
    static final Map<String, ScreenFactory<?, ?>> registered = new LinkedHashMap<>();
    static final List<Object> linked = new ArrayList<>();
    public static void add(String key, ScreenFactory<?, ?> factory) {
        if (registered.put(key, factory) != null) throw new AssertionError(key);
    }
    public static void link(Object factory) {
        if (!(factory instanceof ScreenFactory<?, ?>)) throw new AssertionError();
        linked.add(factory);
    }
    static ClassNode read() throws Exception {
        var node = new ClassNode();
        new ClassReader(NAME).accept(node, 0);
        return node;
    }
    static Map<String,List<Object>> mapping(ClassNode node) {
        var result = new LinkedHashMap<String,List<Object>>();
        for (var m : node.methods) if (m.name.equals("registerScreens")) {
            for (var op : m.instructions) if (op instanceof InvokeDynamicInsnNode indy) {
                var key = ((FieldInsnNode) indy.getPrevious()).name;
                var target = (Handle) indy.bsmArgs[1];
                if (target.getTag() == H_INVOKESTATIC) {
                    var bridge = node.methods.stream().filter(b -> b.name.equals(target.getName())).findFirst().orElseThrow();
                    indy = (InvokeDynamicInsnNode) bridge.instructions.getFirst();
                }
                if (result.put(key,List.of(indy.bsmArgs)) != null) throw new AssertionError(key);
            }
        }
        return result;
    }
    static void guard() throws Exception {
        var changed = read();
        for (var m : changed.methods) if (m.name.equals("registerScreens"))
            for (var op : m.instructions) if (op instanceof InvokeDynamicInsnNode dyn
                    && ((FieldInsnNode)op.getPrevious()).name.equals("STEAM_ENGINE_SCREEN"))
                dyn.name = "different";
        var count = changed.methods.size();
        assert !DeferredScreens.apply(changed) && count == changed.methods.size();
        assert mapping(changed).equals(mapping(read()));
    }
    static byte[] isolate(ClassNode node, boolean link) {
        for (var m : node.methods) for (var op : m.instructions.toArray()) {
            if (m.name.equals("<clinit>") && op instanceof MethodInsnNode call && call.name.equals("ofExtended")) {
                m.instructions.insertBefore(op, new InsnNode(POP));
                m.instructions.set(op, new InsnNode(ACONST_NULL));
            } else if (m.name.equals("registerScreens")) {
                if (op instanceof FieldInsnNode f && f.getOpcode() == GETSTATIC)
                    m.instructions.set(f, new LdcInsnNode(f.name));
                if (op instanceof MethodInsnNode call && call.name.equals("registerScreenFactory")) {
                    call.owner = "CheckScreens";
                    call.name = "add";
                    call.desc = call.desc.replace("Lnet/minecraft/world/inventory/MenuType;", "Ljava/lang/String;");
                }
            } else if (link && m.name.startsWith("exile$linkScreen$") && op.getOpcode() == INVOKEINTERFACE) {
                for (int i = 0; i < 3; i++) m.instructions.insertBefore(op, new InsnNode(POP));
                m.instructions.insertBefore(op, new MethodInsnNode(INVOKESTATIC, "CheckScreens", "link", "(Ljava/lang/Object;)V", false));
                m.instructions.set(op, new InsnNode(ACONST_NULL));
            }
        }
        var writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        if (!CheckScreens.class.desiredAssertionStatus()) throw new AssertionError();
        guard();
        var node = read();
        var keys = mapping(node);
        assert keys.size() == 37;
        boolean patch = args[0].equals("patch");
        boolean link = args.length > 1;
        {
            var transformer = OfflineMixin.start("screens.json");
            try (var in = ClassLoader.getSystemResourceAsStream(NAME.replace('.','/') + ".class")) {
                node = new ClassNode();
                new ClassReader(transformer.transformClassBytes(NAME,NAME,in.readAllBytes())).accept(node,0);
            }
        }
        if (patch) {
            assert DeferredScreens.apply(node);
            assert !DeferredScreens.apply(node);
            assert mapping(node).equals(keys);
        }
        var bytes = isolate(node,link);
        var loader = new CheckScreens();
        loader.defineClass(NAME,bytes,0,bytes.length);
        var run = Class.forName(NAME,true,loader).getMethod("registerScreens");
        var meta = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().equals("Metaspace")).findFirst().orElseThrow();
        var classes = ManagementFactory.getClassLoadingMXBean();
        System.out.printf("warm=%d%n",1);
        long before = meta.getUsage().getUsed(), loaded = classes.getTotalLoadedClassCount();
        run.invoke(null);
        long after = meta.getUsage().getUsed(), total = classes.getTotalLoadedClassCount();
        assert List.copyOf(registered.keySet()).equals(List.copyOf(keys.keySet()));
        if (link) {
            for (int i = 0; i < 2; i++)
                for (var factory : registered.values()) factory.create(null,null,null);
            assert linked.size() == 74;
            assert linked.subList(0,37).equals(linked.subList(37,74));
            assert new HashSet<>(linked).size() == 20;
        }
        long last = meta.getUsage().getUsed();
        System.out.printf("%s keys=%d classes=%d meta=%d calls=%d finalMeta=%d%n",
                args[0],keys.size(),total-loaded,after-before,linked.size(),last-before);
    }
}
