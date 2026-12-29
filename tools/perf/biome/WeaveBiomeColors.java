import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

public final class WeaveBiomeColors {
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("colors.json");
        String owner = "com.github.alexmodguy.alexscaves.client.event.ClientEvents";
        try (var in = ClassLoader.getSystemResourceAsStream(owner.replace('.', '/') + ".class")) {
            byte[] stock = in.readAllBytes();
            isolate(stock, "original");
            isolate(transformer.transformClassBytes(owner, owner, stock), "woven");
        }
        for (String suffix : new String[]{"$Vec3Fetcher", ""}) {
            String target = "com.github.alexmodguy.alexscaves.server.level.biome.BiomeSampler" + suffix;
            String file = target.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(file)) {
                byte[] stock = in.readAllBytes();
                byte[] bytes = transformer.transformClassBytes(target, target, stock);
                if (Arrays.equals(bytes, stock)) throw new AssertionError("Missing hook on " + target);
                Path path = Path.of("woven", file);
                Files.createDirectories(path.getParent());
                Files.write(path, bytes);
            }
        }
    }

    // Preserve the real lambda bodies and redirect after transformation. Skip unrelated event bootstrap.
    private static void isolate(byte[] bytes, String folder) throws Exception {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        var writer = new ClassWriter(0);
        writer.visit(node.version, Opcodes.ACC_PUBLIC, node.name, null, "java/lang/Object", null);
        int count = 0;
        for (var m : node.methods) {
            if (!m.name.contains("exile$unpackBiomeColor") && !m.name.matches("lambda\\$(tickClient\\$8|calculateBiome(Water)?FogColor\\$[67])"))
                continue;
            m.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC;
            m.accept(writer);
            count++;
        }
        if (count != (folder.equals("original") ? 3 : 4)) throw new AssertionError(count);
        writer.visitEnd();
        Path path = Path.of(folder, node.name + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, writer.toByteArray());
    }
}
