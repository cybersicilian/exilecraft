import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Model a second source of early class resolution without running event handlers or registries. */
final class AttributeLinks {
    private static final String EVENT = "Lnet/neoforged/neoforge/event/entity/EntityAttributeCreationEvent;";

    /** Include direct references in attribute callbacks and the registration owners' static initializers.
     * Branches may overcount. Calls through helpers, other hooks and reflection may undercount. */
    static Set<String> collect(List<String> targets, Set<String> owners) throws Exception {
        var names = new HashSet<>(targets);
        var links = new TreeSet<String>();
        for (var file : Files.readAllLines(Path.of("owners"))) {
            try (var archive = new ZipFile(file)) {
                var entries = archive.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (!entry.getName().endsWith(".class")) continue;
                    String name = entry.getName().substring(0, entry.getName().length() - 6);
                    byte[] bytes;
                    try (var stream = archive.getInputStream(entry)) { bytes = stream.readAllBytes(); }
                    if (!owners.contains(name) && !new String(bytes, StandardCharsets.ISO_8859_1).contains(EVENT))
                        continue;
                    var node = new ClassNode();
                    new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    for (var m : node.methods) {
                        if (!(owners.contains(name) && m.name.equals("<clinit>")) && !m.desc.contains(EVENT)) continue;
                        for (var op : m.instructions) {
                            // Exclude factory lambdas. Those links are already measured separately.
                            if (op instanceof MethodInsnNode call && call.getOpcode() == INVOKESTATIC) links.add(call.owner);
                            if (op instanceof FieldInsnNode field && (op.getOpcode() == GETSTATIC || op.getOpcode() == PUTSTATIC))
                                links.add(field.owner);
                            if (op instanceof LdcInsnNode load && load.cst instanceof Type type && type.getSort() == Type.OBJECT)
                                links.add(type.getInternalName());
                            if (op instanceof TypeInsnNode type && op.getOpcode() == NEW) links.add(type.desc);
                        }
                    }
                }
            }
        }
        links.retainAll(names);
        return links;
    }
}
