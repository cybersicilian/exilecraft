import com.cybersicilian.exile.compat.CompatMixinPlugin;
import java.lang.reflect.Proxy;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.Predicate;
import org.joml.Vector3d;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Replay the installed Sable handler with synthetic world queries and a collision observer. */
public final class CheckParticleContacts extends ClassLoader {
    private static final String PARTICLE = "net.minecraft.client.particle.Particle";
    private static final String BASE = Type.getInternalName(Fixture.class);
    private static final String CONTACT = Type.getInternalName(Contact.class);

    public record Contact(int id, boolean isRemoved) {
        @Override public int hashCode() { return id % 7; } // Force chains past multiple resizes.
    }

    public static class Fixture {
        public Vector3d sable$inheritedVelocity = new Vector3d(.25, -.5, 1);
        public Vector3d sable$localTrackingAnchor;
        public Contact sable$trackingSubLevel;
        public boolean onGround;
        public Iterable<Contact> scan;
        final List<Contact> seen = new ArrayList<>();
        public void hit(Contact contact, Vector3d a, Vector3d b, Vector3d c, Vector3d d, Vector3d e) {
            assert a != null && b != null && c != null && d != null && e != null;
            assert a != b && a != c && a != d && a != e && b != c && b != d && b != e && c != d && c != e && d != e;
            seen.add(contact);
        }
    }

    private static AbstractInsnNode find(AbstractInsnNode i, Predicate<AbstractInsnNode> match) {
        for (; i != null; i = i.getNext()) if (match.test(i)) return i;
        throw new AssertionError("Sable move method changed");
    }

    private static void cut(InsnList code, AbstractInsnNode first, AbstractInsnNode limit) {
        while (first != limit) {
            var next = first.getNext();
            code.remove(first);
            first = next;
        }
    }

    private static boolean slot(AbstractInsnNode i, int index) {
        return i instanceof VarInsnNode v && v.getOpcode() == ASTORE && v.var == index;
    }

    private Class<?> replay(boolean optimized) throws Exception {
        var mixin = OfflineMixin.start(optimized ? new String[]{"base.json", "share.json"} : new String[]{"base.json"});
        com.bawnorton.mixinsquared.MixinSquaredBootstrap.init();
        var cls = new ClassNode();
        try (var in = getResourceAsStream(PARTICLE.replace('.', '/') + ".class")) {
            var bytes = mixin.transformClassBytes(PARTICLE, PARTICLE, in.readAllBytes());
            new ClassReader(bytes).accept(new ClassRemapper(cls, new SimpleRemapper(Map.of(
                    "dev/ryanhcode/sable/sublevel/SubLevel", CONTACT,
                    "dev/ryanhcode/sable/sublevel/ClientSubLevel", CONTACT))),
                    ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        }
        var move = cls.methods.stream().filter(m -> m.name.endsWith("$sable$moveWithSubLevels")).findFirst().orElseThrow();
        var code = move.instructions;
        int factories = 0, additions = 0;
        for (var i : code) if (i instanceof MethodInsnNode m) {
            if (m.name.endsWith("$exile$smallContacts")) factories++;
            if (m.owner.endsWith("/ObjectSet") && m.name.equals("add")) additions++;
        }
        assert factories == (optimized ? 1 : 0) && additions == 2;
        var start = find(code.getFirst(), i -> optimized
                ? i instanceof MethodInsnNode m && m.name.endsWith("$exile$smallContacts")
                : i instanceof TypeInsnNode n && n.desc.endsWith("/ObjectOpenHashSet"));
        cut(code, code.getFirst(), optimized ? start.getPrevious() : start);
        var set = find(start, i -> slot(i, 10));
        var query = find(set, i -> i instanceof MethodInsnNode m && m.name.equals("getAllIntersecting"));
        cut(code, set.getNext(), query.getNext());
        code.insert(set, new FieldInsnNode(GETFIELD, BASE, "scan", "Ljava/lang/Iterable;"));
        code.insert(set, new VarInsnNode(ALOAD, 0));

        var iterator = find(set, i -> i instanceof MethodInsnNode m && m.owner.endsWith("/ObjectSet") && m.name.equals("iterator"));
        var end = ((JumpInsnNode)find(iterator, i -> i.getOpcode() == IFEQ)).label;
        var entry = find(iterator, i -> slot(i, 20));
        var back = end.getPrevious();
        assert back.getOpcode() == GOTO;
        cut(code, entry.getNext(), back);
        for (int index : new int[]{0, 20, 12, 13, 14, 15, 16}) code.insertBefore(back, new VarInsnNode(ALOAD, index));
        code.insertBefore(back, new MethodInsnNode(INVOKEVIRTUAL, BASE, "hit",
                "(L" + CONTACT + ";" + "Lorg/joml/Vector3d;".repeat(5) + ")V"));
        var ground = find(end, i -> i instanceof FieldInsnNode f && f.getOpcode() == PUTFIELD && f.name.equals("onGround"));
        cut(code, ground.getNext(), null);
        code.add(new InsnNode(RETURN));
        move.access = ACC_PUBLIC;
        move.name = "move";
        var out = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(V21, ACC_PUBLIC | ACC_SUPER, cls.name, null, BASE, null);
        var init = out.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(ALOAD, 0);
        init.visitMethodInsn(INVOKESPECIAL, BASE, "<init>", "()V", false);
        init.visitInsn(RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
        for (var m : cls.methods) if (m == move || m.name.endsWith("$exile$smallContacts")) m.accept(out);
        out.visitEnd();
        var bytes = out.toByteArray();
        return defineClass(PARTICLE, bytes, 0, bytes.length);
    }

    private static int calls;
    private static final Operation<Void> MOTION = args -> {
        assert args.length == 3 && (double)args[0] == 1.25 && (double)args[1] == 1.5 && (double)args[2] == 4.0;
        calls++;
        return null;
    };

    private static IModInfo mod(String id, String version) {
        var v = new DefaultArtifactVersion(version);
        return (IModInfo) Proxy.newProxyInstance(CheckParticleContacts.class.getClassLoader(),
                new Class<?>[]{IModInfo.class}, (instance, method, args) -> switch (method.getName()) {
                    case "getModId" -> id;
                    case "getVersion" -> v;
                    default -> throw new AssertionError(method.getName());
                });
    }

    private static void gates() {
        LoadingModList.expected = "sable";
        var plugin = new CompatMixinPlugin();
        var name = "com.cybersicilian.exile.compat.mixin.sable.ParticleContactsMixin";
        var key = "exilecraft.optimize.particleContacts";
        var pin = mod("sable", "2.0.6");
        for (String value : new String[]{null, "true", "false"}) {
            if (value == null) System.clearProperty(key);
            else System.setProperty(key, value);
            LoadingModList.file = null;
            assert !plugin.shouldApplyMixin(PARTICLE, name);
            LoadingModList.file = new ModFileInfo(List.of(mod("sable", "2.0.7"), mod("other", "2.0.6")));
            assert !plugin.shouldApplyMixin(PARTICLE, name);
            LoadingModList.file = new ModFileInfo(List.of(pin));
            assert plugin.shouldApplyMixin(PARTICLE, name) == !"false".equals(value);
        }
        System.clearProperty(key);
    }

    public static void main(String... args) throws Throwable {
        gates();
        var type = new CheckParticleContacts().replay(args[0].equals("shared"));
        var p = (Fixture)type.getConstructor().newInstance();
        var move = MethodHandles.lookup().findVirtual(type, "move",
                MethodType.methodType(void.class, double.class, double.class, double.class, Operation.class)).bindTo(p);
        var scan = new ArrayList<Contact>();
        p.scan = scan;
        for (int n = 0; n <= 96; n++) {
            for (Contact tracked : new Contact[]{null, new Contact(1, false), new Contact(-1, true)}) {
                var expected = new ObjectOpenHashSet<Contact>();
                for (Contact c : scan) expected.add(c);
                if (tracked != null) expected.add(tracked);
                p.sable$trackingSubLevel = tracked;
                p.sable$localTrackingAnchor = new Vector3d();
                p.onGround = n % 2 == 0;
                p.seen.clear();
                move.invokeExact(1d, 2d, 3d, MOTION);
                assert p.seen.equals(new ArrayList<>(expected)) : n;
                assert p.onGround == (n % 2 == 0);
                boolean removed = tracked != null && tracked.isRemoved();
                assert p.sable$trackingSubLevel == (removed ? null : tracked);
                assert (p.sable$localTrackingAnchor == null) == removed;
            }
            scan.add(new Contact(n, false));
            scan.add(new Contact(n, false));
        }
        assert calls == 291;
        System.out.println(args[0] + " passed 291 moves and version/option checks");
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (int n : new int[]{0, 1, 2}) {
            p.scan = scan.subList(0, n * 2);
            for (int run = 0; run < 2; run++) {
                long start = bean.getCurrentThreadAllocatedBytes();
                for (int i = 0; i < 50000; i++) {
                    p.seen.clear();
                    move.invokeExact(1d, 2d, 3d, MOTION);
                }
                long bytes = bean.getCurrentThreadAllocatedBytes() - start;
                if (run == 1) System.out.printf("%s contacts=%d bytes/move=%.1f%n", args[0], n, bytes / 50000.0);
            }
        }
        assert calls == 300291;
    }
}
