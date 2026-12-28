import java.util.*;
import java.nio.file.*;
import org.objectweb.asm.ClassReader;
import static org.objectweb.asm.Opcodes.*;
import org.objectweb.asm.tree.*;

public class CheckModScans {
    static final String FM = "de.keksuccino.fancymenu.customization.element.elements.button.custombutton.LayerScopedTemplateCache";
    static final String FL = "za.co.infernos.fairylights.server.fastener.CollectFastenersEvent";
    static final String SS = "sereneseasons.config.SeasonsConfig";
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("scans.json");
        for (var name : List.of(FL, SS, FM)) {
            try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                var raw = in.readAllBytes();
                var bytes = transformer.transformClassBytes(name, name, raw);
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                int calls = 0;
                for (var method : node.methods) for (var inst : method.instructions)
                    if (inst instanceof MethodInsnNode call && call.name.contains("exile$")) calls++;
                System.out.println(name + " calls " + calls);
                assert calls == (name.equals(FL) ? 2 : 1);
                write("original", name, raw);
                write("patched", name, bytes);
            }
        }
    }
    private static void write(String mode, String name, byte[] bytes) throws Exception {
        if (name.equals(SS)) {
            // Keep the installed query, isolate it from the config framework.
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            node.superName = "java/lang/Object";
            node.methods.removeIf(m -> !m.name.equals("isDimensionWhitelisted") && !m.name.contains("exile$"));
            node.fields.removeIf(f -> !f.name.equals("whitelistedDimensions") && !f.name.contains("exile$"));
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
