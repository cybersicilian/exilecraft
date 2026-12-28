import com.sun.management.ThreadMXBean;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.Function;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;

/** Weave the installed .7 classes, then exercise the changed loops without a world or graphics context. */
public final class CheckFrameLoops extends ClassLoader {
    private static final ThreadMXBean ALLOC = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static final String SKY = "com.crist.celestech.cliente.cielo.";
    private static final String SPRITES = SKY + "DibujoCielo$Sprites";
    private static final String CULL = "dev.tr7zw.entityculling.EntityCullingModBase";
    private static final String AIR = "team.creative.ambientsounds.environment.pocket.AirPocketScanner";
    private static IMixinTransformer transformer;
    public static volatile Object last;

    private static ClassNode load(String name, boolean weave) throws Exception {
        byte[] bytes;
        try (var in = getSystemResourceAsStream(name.replace('.', '/') + ".class")) { bytes = in.readAllBytes(); }
        var node = new ClassNode();
        new ClassReader(weave ? transformer.transformClassBytes(name, name, bytes) : bytes).accept(node, 0);
        return node;
    }

    private Class<?> define(ClassNode node) {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        var bytes = writer.toByteArray();
        return defineClass(null, bytes, 0, bytes.length);
    }

    private static MethodHandle bind(Object receiver, String name, Class<?>... types) throws Exception {
        var m = receiver.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return MethodHandles.lookup().unreflect(m).bindTo(receiver);
    }

    // Preserve the original argument construction. Replace only the downstream draw with a key sink.
    private static MethodHandle stars(boolean weave) throws Exception {
        var node = load(SPRITES, weave);
        int replacements = 0, seeded = 0;
        for (var m : node.methods) {
            if (!m.name.equals("poner") && !m.name.equals("cuadro")) continue;
            if (m.desc.startsWith("(Lcom/crist/celestech/cliente/cielo/TexturasCielo$Clave;")) {
                m.instructions.clear();
                m.localVariables = null;
                m.visitVarInsn(ALOAD, 1);
                m.visitFieldInsn(PUTSTATIC, "CheckFrameLoops", "last", "Ljava/lang/Object;");
                m.visitInsn(RETURN);
            }
            for (var i : m.instructions) if (i instanceof MethodInsnNode call) {
                if (call.name.contains("exile$textureKey")) replacements++;
                if (call.name.equals("<init>") && call.owner.endsWith("$Clave") && call.desc.endsWith(";J)V")) seeded++;
            }
        }
        assert replacements == (weave ? 3 : 0) && seeded == 1;
        var ctor = new CheckFrameLoops().define(node).getDeclaredConstructor(Matrix4f.class);
        ctor.setAccessible(true);
        Object sprites = ctor.newInstance(new Matrix4f());
        Class<?> texture = Class.forName(SKY + "TexturasCielo$Textura");
        var put = bind(sprites, "poner", texture, Vec3.class, float.class, float.class, float.class,
                float.class, float.class, int.class, float.class);
        return put.asType(put.type().changeParameterType(0, Object.class));
    }

    // Keep the installed registration and query code (including the generated Operation bridges).
    // Stand in for Entity and BlockEntity with two distinct JVM types and omit the game bootstrap.
    private static Object culling(boolean weave) throws Exception {
        var node = load(CULL, weave);
        int injected = 0;
        for (var m : node.methods) {
            for (var i : m.instructions) if (i instanceof MethodInsnNode call &&
                    (call.name.contains("exile$blockRules") || call.name.contains("exile$entityRules")
                    || call.name.contains("exile$checkBlock") || call.name.contains("exile$checkEntity"))) injected++;
        }
        assert injected == (weave ? 4 : 0);
        node.interfaces.clear();
        node.access &= ~ACC_ABSTRACT;
        node.superName = "java/lang/Object";
        node.fields.removeIf(f -> !f.name.startsWith("dynamic") && !f.name.startsWith("exile$"));
        node.methods.removeIf(m -> !m.name.contains("Dynamic") && !m.name.contains("exile$"));
        var ctor = node.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        for (var f : node.fields) if (f.name.startsWith("dynamic")) {
            ctor.visitVarInsn(ALOAD, 0);
            ctor.visitTypeInsn(NEW, "java/util/HashSet");
            ctor.visitInsn(DUP);
            ctor.visitMethodInsn(INVOKESPECIAL, "java/util/HashSet", "<init>", "()V", false);
            ctor.visitFieldInsn(PUTFIELD, node.name, f.name, f.desc);
        }
        ctor.visitInsn(RETURN);
        var fixture = new ClassNode();
        node.accept(new ClassRemapper(fixture, new SimpleRemapper(Map.of(
                "dev/tr7zw/entityculling/access/Cullable", "java/lang/Object",
                "net/minecraft/world/level/block/entity/BlockEntity", "java/lang/String",
                "net/minecraft/world/entity/Entity", "java/lang/Integer"))));
        return new CheckFrameLoops().define(fixture).getDeclaredConstructor().newInstance();
    }

    private static MethodHandle[] rules(String kind, Object value) throws Throwable {
        var methods = new MethodHandle[2];
        var calls = new ArrayList<Integer>();
        Function<Object,Boolean> a = x -> { calls.add(1); return false; };
        Function<Object,Boolean> b = x -> { calls.add(2); return x.equals(value); };
        List<Integer> order = null;
        for (int i = 0; i < 2; i++) {
            Object mod = culling(i == 1);
            var add = bind(mod, "addDynamic" + kind + "Whitelist", Function.class);
            var check = bind(mod, "is" + kind + "DynamicWhitelisted", Object.class);
            assert !(boolean)check.invokeExact(value);
            add.invokeExact(a);
            add.invokeExact(a);
            calls.clear();
            assert !(boolean)check.invokeExact(value) && calls.equals(List.of(1));
            add.invokeExact(b);
            calls.clear();
            assert !(boolean)check.invokeExact((Object)null) && calls.isEmpty();
            assert !(boolean)check.invokeExact(new Object()) && calls.isEmpty();
            assert (boolean)check.invokeExact(value);
            if (i == 0) order = List.copyOf(calls);
            else assert calls.equals(order);
            Object fresh = culling(i == 1);
            bind(fresh, "addDynamic" + kind + "Whitelist", Function.class)
                    .invokeExact((Function<Object, Boolean>)x -> x == value);
            methods[i] = bind(fresh, "is" + kind + "DynamicWhitelisted", Object.class);
        }
        return methods;
    }

    private static void directions() throws Exception {
        for (boolean weave : new boolean[]{false, true}) {
            int count = 0;
            for (var m : load(AIR, weave).methods) if (m.name.equals("scan")) {
                for (var i : m.instructions) if (i instanceof MethodInsnNode call &&
                        (call.name.contains("exile$directions") || (call.name.equals("values")
                                && call.owner.equals("net/minecraft/core/Direction")))) {
                    assert call.name.contains("exile$directions") == weave;
                    var next = call.getNext();
                    if (count++ == 0) assert next.getOpcode() == ARRAYLENGTH;
                    else assert next.getOpcode() == ILOAD && next.getNext().getOpcode() == AALOAD;
                }
            }
            assert count == 2;
        }
    }

    private static void draw(MethodHandle put, Object texture) throws Throwable {
        put.invokeExact(texture, (Vec3)null, 0f, 0f, 1f, 1f, 0f, 1, 1f);
    }

    private static void measure(String label, MethodHandle method, Object value, boolean sky) throws Throwable {
        long id = Thread.currentThread().threadId();
        long start = System.nanoTime(), bytes = ALLOC.getThreadAllocatedBytes(id);
        int hits = 0;
        for (int j = 0; j < 1_000_000; j++) {
            if (sky) draw(method, value);
            else if ((boolean)method.invokeExact(value)) hits++;
        }
        long duration = System.nanoTime() - start;
        long allocated = ALLOC.getThreadAllocatedBytes(id) - bytes;
        assert sky || hits == 1_000_000;
        System.out.printf("%s %.2f MiB %.2f ms%n", label, allocated / 1048576., duration / 1e6);
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckFrameLoops.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        transformer = OfflineMixin.start("frames.json");
        directions();
        var keys = new MethodHandle[]{stars(false), stars(true)};
        var textures = Class.forName(SKY + "TexturasCielo$Textura").getEnumConstants();
        for (Object texture : textures) {
            draw(keys[0], texture);
            Object original = last;
            draw(keys[1], texture);
            Object key = last;
            assert original.equals(key);
            draw(keys[1], texture);
            assert key == last;
        }
        var checks = rules("BlockEntity", "test");
        rules("Entity", 123);
        System.out.println("PASS transformed directions, " + textures.length + " sky keys and both rule lists");
        System.out.println("One million calls per row, first pair warms up. 0 = installed, 1 = transformed");
        for (int i = 0; i < 4; i++) for (int j = 0; j < 2; j++) {
            measure("sky " + j, keys[j], textures[0], true);
            measure("rules " + j, checks[j], "test", false);
        }
    }
}
