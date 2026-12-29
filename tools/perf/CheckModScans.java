import java.util.*;
import java.nio.file.*;
import org.objectweb.asm.ClassReader;
import static org.objectweb.asm.Opcodes.*;
import org.objectweb.asm.tree.*;

public class CheckModScans {
    static final String SLOT = "io.wispforest.accessories.impl.ExpandedSimpleContainer";
    static final String ORDER = "io.wispforest.accessories_compat.utils.ImmutableDelegatingMap";
    static final String FM = "de.keksuccino.fancymenu.customization.element.elements.button.custombutton.LayerScopedTemplateCache";
    static final String FL = "za.co.infernos.fairylights.server.fastener.CollectFastenersEvent";
    static final String SS = "sereneseasons.config.SeasonsConfig";
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("scans.json");
        for (var name : List.of(SLOT, ORDER, FL, SS, FM)) {
            try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                var raw = in.readAllBytes();
                var bytes = transformer.transformClassBytes(name, name, raw);
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                if (name.equals(ORDER)) {
                    var plugin = new com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin();
                    String hook = "com.cybersicilian.exile_core.mixin.compat.accessories_compat_layer.SlotOrderMixin";
                    // Drift in an accessor must leave that factory untouched.
                    var drift = new ClassNode();
                    new ClassReader(bytes).accept(drift, 0);
                    for (var method : drift.methods) for (var inst : method.instructions)
                        if (inst instanceof MethodInsnNode call && call.name.endsWith("Comparator"))
                            call.name = "unknownComparator";
                    plugin.postApply(name, drift, hook, null);
                    for (var method : drift.methods) for (var inst : method.instructions)
                        if (inst instanceof MethodInsnNode call) assert !call.owner.endsWith("/SortedIterator");
                    plugin.postApply(name, node, hook, null);
                    var writer = new org.objectweb.asm.ClassWriter(0);
                    node.accept(writer);
                    bytes = writer.toByteArray();
                }
                int calls = 0;
                for (var method : node.methods) for (var inst : method.instructions)
                    if (inst instanceof MethodInsnNode call && (call.name.contains("exile$")
                            || call.owner.endsWith("/SortedIterator") && call.name.equals("sorted"))) calls++;
                System.out.println(name + " calls " + calls);
                assert calls == (name.equals(FL) ? 2 : name.equals(ORDER) ? 3 : 1);
                write("original", name, raw);
                write("patched", name, bytes);
            }
        }
    }
    private static void write(String mode, String name, byte[] bytes) throws Exception {
        if (name.equals(SLOT) || name.equals(SS)) {
            // Keep the installed query, isolate it from the config framework.
            // For Accessories the fixture supplies the slot count and a recording logger.
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            boolean slot = name.equals(SLOT);
            node.superName = slot ? "SlotFixture" : "java/lang/Object";
            node.interfaces.clear();
            String query = slot ? "validIndex" : "isDimensionWhitelisted";
            node.methods.removeIf(m -> !m.name.equals(query) && !m.name.contains("exile$"));
            node.fields.removeIf(f -> slot || !f.name.equals("whitelistedDimensions") && !f.name.contains("exile$"));
            var ctor = node.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
            ctor.visitVarInsn(ALOAD, 0);
            ctor.visitMethodInsn(INVOKESPECIAL, node.superName, "<init>", "()V", false);
            ctor.visitInsn(RETURN);
            ctor.visitMaxs(1, 1);
            var writer = new org.objectweb.asm.ClassWriter(0);
            node.accept(writer);
            bytes = writer.toByteArray();
        }
        Path path = Path.of(mode, name.replace('.', '/') + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }
}
