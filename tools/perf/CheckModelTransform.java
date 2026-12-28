import java.nio.file.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Run the pinned ModernFix mixin and verify the one call in its generated model-loading lambda. */
public final class CheckModelTransform {
    public static void main(String[] args) throws Exception {
        boolean dynamic = Boolean.parseBoolean(args[0]);
        var transformer = dynamic ? OfflineMixin.start("modern.json", "index.json", "paths.json")
                : OfflineMixin.start("index.json", "paths.json");
        String manager = "net.minecraft.client.resources.model.ModelManager";
        for (String name : new String[]{manager, "net.minecraft.server.packs.PathPackResources",
                "net.minecraft.server.packs.resources.Resource"}) {
            String path = name.replace('.', '/') + ".class";
            try (var in = CheckModelTransform.class.getClassLoader().getResourceAsStream(path)) {
                var bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                if (manager.equals(name)) checkHook(bytes, dynamic);
                if (dynamic) {
                    var output = Path.of("transformed", path);
                    Files.createDirectories(output.getParent());
                    Files.write(output, bytes);
                }
            }
        }
    }

    private static void checkHook(byte[] bytes, boolean dynamic) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int calls = 0;
        for (var method : node.methods) {
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call) || !call.name.endsWith("exile$indexModels")) continue;
                if (!method.name.contains("lambda$deferBlockModelLoad$")
                        || !(call.getPrevious() instanceof MethodInsnNode freeze)
                        || !freeze.owner.equals("java/util/Map") || !freeze.name.equals("copyOf"))
                    throw new AssertionError(method.name);
                calls++;
            }
        }
        if (calls != (dynamic ? 1 : 0)) throw new AssertionError("unexpected hooks " + calls);
        System.out.println("PASS dynamic model loading=" + dynamic + " hooks=" + calls);
    }
}
