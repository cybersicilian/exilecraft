import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

public final class WeaveLightSections {
    private static final String TARGET = "dev.ryanhcode.sable.neoforge.compatibility.flywheel.SableFlywheelLightStorage";
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.sable.LightSectionsMixin";
    private static final String DESC = "(Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;J)Z";

    private static void pins(String sable, String flywheel) {
        LoadingModList.installed = new HashMap<>();
        if (sable != null) LoadingModList.installed.put("sable",
                new ModFileInfo(List.of(CheckOptimizationOptions.mod("sable", sable))));
        if (flywheel != null) LoadingModList.installed.put("flywheel",
                new ModFileInfo(List.of(CheckOptimizationOptions.mod("flywheel", flywheel))));
    }

    private static void routing(String mode) {
        var plugin = new CompatMixinPlugin();
        var flag = "exilecraft.optimize.lightSections";
        System.setProperty("exilecraft.compact", Boolean.toString(mode.equals("compact")));
        for (String sable : new String[]{null, "2.0.5", "2.0.6"}) {
            for (String flywheel : new String[]{null, "1.0.5", "1.0.6"}) {
                pins(sable, flywheel);
                for (String value : new String[]{null, "true", "false"}) {
                    if (value == null) System.clearProperty(flag); else System.setProperty(flag, value);
                    for (String bypass : List.of("true", "false")) {
                        System.setProperty("exilecraft.originalFrameLoops", bypass);
                        boolean expected = "2.0.6".equals(sable) && "1.0.6".equals(flywheel)
                                && !"false".equals(value) && bypass.equals("false");
                        assert plugin.shouldApplyMixin(TARGET, MIXIN) == expected;
                    }
                }
            }
        }
        if (mode.equals("original")) System.setProperty(flag, "false"); else System.clearProperty(flag);
    }

    private static byte[] bytes(ClassNode node) {
        var writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    // Feed the original field access and a merged helper to the same postApply hook.
    private static void drift(byte[] original, ClassNode merged) {
        var helper = merged.methods.stream().filter(m -> m.name.equals("exile$hasSection")).findFirst().orElseThrow();
        for (int trial = 0; trial <= 4; trial++) {
            var target = new ClassNode();
            new ClassReader(original).accept(target, 0);
            if (trial != 1) target.methods.add(helper);
            for (var method : target.methods) {
                if (method.name.startsWith("lambda$updateLightSections$") && trial == 2) {
                    for (var op : method.instructions) {
                        if (op instanceof MethodInsnNode call && call.name.equals("containsKey")) call.name = "containsValue";
                    }
                }
                if (!method.name.equals("updateLightSections")) continue;
                for (var op : method.instructions) {
                    if (trial == 3 && op instanceof FieldInsnNode field && field.name.equals("scene2SectionArenaIndexMap"))
                        field.name = "anotherMap";
                    if (trial == 4 && op instanceof MethodInsnNode call && call.name.equals("anyMatch"))
                        call.name = "noneMatch";
                }
            }
            var before = bytes(target);
            new CompatMixinPlugin().postApply(TARGET, target, MIXIN, null);
            assert Arrays.equals(before, bytes(target)) == (trial != 0) : trial;
        }
        System.out.println("PASS positive control and four unchanged fallback cases");
    }

    public static void main(String[] args) throws Exception {
        routing(args[0]);
        var transform = OfflineMixin.start("light.json");
        var resource = "/" + TARGET.replace('.', '/') + ".class";
        var node = new ClassNode();
        byte[] original;
        try (var in = WeaveLightSections.class.getResourceAsStream(resource)) {
            original = in.readAllBytes();
            new ClassReader(transform.transformClassBytes(TARGET, TARGET, original)).accept(node, 0);
        }
        boolean enabled = !args[0].equals("original");
        var update = node.methods.stream().filter(m -> m.name.equals("updateLightSections")).findFirst().orElseThrow();
        int direct = 0, streams = 0;
        for (var op : update.instructions) if (op instanceof MethodInsnNode call) {
            if (call.name.equals("anyMatch")) streams++;
            if (call.name.equals("exile$hasSection")) direct++;
        }
        assert streams == (enabled ? 0 : 1) && direct == (enabled ? 1 : 0) : streams + "/" + direct;
        if (enabled) drift(original, node);
        isolate(node, update, enabled);
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        var path = Path.of(args[0], node.name + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, writer.toByteArray());
    }

    // Execute the actual transformed expression. Substitute only the world-supplied map and packed key.
    private static void isolate(ClassNode node, MethodNode update, boolean enabled) {
        var check = new MethodNode(ACC_PUBLIC | ACC_STATIC, "check", DESC, null, null);
        var code = check.instructions;
        for (var op : update.instructions) {
            if (!(op instanceof FieldInsnNode field) || !field.name.equals("scene2SectionArenaIndexMap")) continue;
            var next = op.getNext();
            if (!(next instanceof VarInsnNode v && v.getOpcode() == LLOAD)
                    && !(next instanceof MethodInsnNode m && m.name.equals("values"))) continue;
            code.add(new VarInsnNode(ALOAD, 0));
            for (var expr = next; expr != null && !(expr instanceof JumpInsnNode); expr = expr.getNext()) {
                if (expr instanceof VarInsnNode var && var.getOpcode() == LLOAD) code.add(new VarInsnNode(LLOAD, 1));
                else code.add(expr.clone(null));
            }
            break;
        }
        assert code.getLast() instanceof MethodInsnNode end && end.name.equals(enabled ? "exile$hasSection" : "anyMatch");
        code.add(new InsnNode(IRETURN));
        node.superName = "java/lang/Object";
        node.interfaces.clear();
        node.signature = null;
        node.fields.clear();
        node.methods.removeIf(m -> !m.name.equals("exile$hasSection") && !m.name.startsWith("lambda$updateLightSections$3"));
        node.methods.add(check);
    }
}
