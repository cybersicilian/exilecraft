import java.nio.file.*;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Write the transformed classes to a temporary classpath before the registry types are loaded. */
public final class WeaveTagSets {
    public static void main(String... args) throws Exception {
        var transformer = OfflineMixin.start("tags.json");
        for (String name : List.of("net.minecraft.core.MappedRegistry", "net.minecraft.core.Holder$Reference")) {
            String resource = name.replace('.', '/') + ".class";
            try (var stream = ClassLoader.getSystemResourceAsStream(resource)) {
                byte[] bytes = transformer.transformClassBytes(name, name, stream.readAllBytes());
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                var calls = new java.util.ArrayList<String>();
                for (var method : node.methods) for (var i : method.instructions)
                    if (i instanceof MethodInsnNode m && m.name.contains("exile$tag")) calls.add(m.name);
                System.out.println(name + " " + calls);
                assert calls.size() == (name.endsWith("Registry") ? 2 : 1);
                var file = Path.of(args[0], resource);
                Files.createDirectories(file.getParent());
                Files.write(file, bytes);
            }
        }
    }
}
