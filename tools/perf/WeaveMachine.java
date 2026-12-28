import java.nio.file.*;
import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

public final class WeaveMachine {
    private static byte[] checkUploads(byte[] woven) {
        var node = new ClassNode();
        new ClassReader(woven).accept(node, 0);
        for (var target : List.of("movil", "hacer")) {
            int calls = 0;
            for (var method : node.methods) if (method.name.equals(target)) {
                for (var insn : method.instructions) if (insn instanceof MethodInsnNode call) {
                    assert !call.name.equals("datos");
                    if (call.name.contains("exile$upload")) calls++;
                }
            }
            assert calls == 1 : target + " wrapped " + calls;
        }
        // Test the actual injected reader, without initializing NeoForge or drawing.
        node.methods.removeIf(m -> m.name.equals("<clinit>"));
        var out = new ClassWriter(0);
        node.accept(out);
        return out.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("machines.json");
        var targets = args.length == 0 ? List.of("MallasMaquina$Pieza", "MallasGpu") : List.of("MallasMaquina");
        for (var target : targets) {
            String name = "com.crist.celestech.cliente.comun." + target;
            String file = name.replace('.', '/') + ".class";
            try (var in = WeaveMachine.class.getClassLoader().getResourceAsStream(file)) {
                var raw = in.readAllBytes();
                var woven = transformer.transformClassBytes(name, name, raw);
                assert !Arrays.equals(raw, woven);
                var path = Path.of("woven", file);
                Files.createDirectories(path.getParent());
                Files.write(path, target.equals("MallasGpu") ? checkUploads(woven) : woven);
                System.out.println("Wove " + name);
            }
        }
    }
}
