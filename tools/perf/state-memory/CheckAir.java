import java.lang.reflect.InvocationTargetException;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Exercise NeoForge's real outer-class read without loading blocks or registries. */
final class CheckAir extends ClassLoader {
    private static final String ROOT = "net/minecraft/world/level/block/state/";
    private static final String OUTER = ROOT + "BlockBehaviour";
    private static final String BASE = OUTER + "$BlockStateBase";
    private static final String STATE = ROOT + "BlockState";

    private static ClassWriter shell(String name, String parent, String parameter, boolean write) {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21, ACC_PUBLIC, name, null, parent, null);
        var m = writer.visitMethod(ACC_PUBLIC, "<init>", "(" + parameter + ")V", null, null);
        m.visitCode();
        m.visitVarInsn(ALOAD, 0);
        if (name.equals(STATE)) m.visitVarInsn(ILOAD, 1);
        m.visitMethodInsn(INVOKESPECIAL, parent, "<init>", name.equals(STATE) ? "(Z)V" : "()V", false);
        if (write) {
            m.visitVarInsn(ALOAD, 0);
            m.visitVarInsn(ILOAD, 1);
            m.visitFieldInsn(PUTFIELD, BASE, "isAir", "Z");
        }
        m.visitInsn(RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
        return writer;
    }

    private Class<?> define(String name, ClassWriter writer) {
        writer.visitEnd();
        var b = writer.toByteArray();
        return defineClass(name.replace('/', '.'), b, 0, b.length);
    }

    void check(ClassNode state, boolean legacy) throws Exception {
        var outer = new ClassNode();
        new ClassReader(OUTER.replace('/', '.')).accept(outer, 0);
        assert outer.nestMembers.contains(BASE) && OUTER.equals(state.nestHostClass);
        var reader = outer.methods.stream().filter(m -> m.name.equals("isAir")
                && m.desc.equals("(L" + STATE + ";)Z")).findFirst().orElseThrow();
        var host = shell(OUTER, "java/lang/Object", "", false);
        host.visitNestMember(BASE);
        reader.accept(host);
        var type = define(OUTER, host);
        var shell = shell(BASE, "java/lang/Object", "Z", !legacy);
        shell.visitNestHost(OUTER);
        var fields = state.fields.stream().filter(f -> f.name.equals("isAir")).toList();
        assert fields.size() == (legacy ? 0 : 1);
        for (var field : fields) {
            assert field.access == (ACC_PRIVATE | ACC_FINAL) && field.desc.equals("Z");
            field.accept(shell);
        }
        define(BASE, shell);
        var block = define(STATE, shell(STATE, BASE, "Z", false));
        var method = type.getDeclaredMethod("isAir", block);
        method.setAccessible(true);
        var owner = type.getConstructor().newInstance();
        for (boolean air : new boolean[]{false, true}) {
            var value = block.getConstructor(boolean.class).newInstance(air);
            try {
                assert (boolean)method.invoke(owner, value) == air;
                assert !legacy;
            } catch (InvocationTargetException failure) {
                if (!legacy || !(failure.getCause() instanceof NoSuchFieldError missing)
                        || !missing.getMessage().contains("isAir")) throw failure;
            }
        }
        System.out.println(legacy ? "KNOWN BROKEN published outer isAir read: NoSuchFieldError"
                : "PASS NeoForge outer isAir read for both values");
    }
}
