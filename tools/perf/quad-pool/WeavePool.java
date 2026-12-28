import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class WeavePool {
    private static byte[] read(String name) throws Exception {
        try (var input = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            return input.readAllBytes();
        }
    }

    private static void write(String folder, String name, byte[] bytes) throws Exception {
        Path path = Path.of(folder, name.replace('.', '/') + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }

    public static void main(String[] args) throws Exception {
        boolean faces = !args[0].equals("stock");
        System.setProperty("exilecraft.experiment.quadFaces", Boolean.toString(faces));
        LoadingModList.installed = Map.of("ferritecore", new ModFileInfo(List.of(
                CheckOptimizationOptions.mod("ferritecore", "7.0.3"))));
        System.setProperty("exilecraft.compact", "true");
        var t = OfflineMixin.start("sodium.json", "access.json", "more.json", "builder.json", "angles.json", "pool.json");
        String angles = "net.minecraft.client.renderer.block.model.BlockElement$Deserializer";
        write(args[0], angles, t.transformClassBytes(angles, angles, read(angles)));
        String builder = "net.minecraft.client.resources.model.SimpleBakedModel$Builder";
        var resultBuilder = t.transformClassBytes(builder, builder, read(builder));
        var b = new ClassNode();
        new ClassReader(resultBuilder).accept(b, 0);
        assert b.methods.stream().anyMatch(m -> m.name.contains("shareFace")) == faces;
        assert b.methods.stream().anyMatch(m -> m.name.contains("deduplicate"));
        write(args[0], builder, resultBuilder);
        String quad = "net.minecraft.client.renderer.block.model.BakedQuad";
        byte[] result = t.transformClassBytes(quad, quad, read(quad));
        var shape = new ClassNode();
        new ClassReader(result).accept(shape, 0);
        assert shape.methods.stream().anyMatch(m -> m.name.equals("setVertices"));
        assert shape.fields.size() == 10 : shape.fields;
        write(args[0], quad, result);
        if (faces) {
            shape.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "extra", "I", null, null));
            var extra = new ClassWriter(0);
            shape.accept(extra);
            write("unknown", quad, extra.toByteArray());
        }

        // Use NeoForge's exact normal packing without bootstrapping client events.
        String hooks = "net.neoforged.neoforge.client.ClientHooks";
        var node = new ClassNode();
        new ClassReader(read(hooks)).accept(node, 0);
        node.fields.clear();
        node.methods.removeIf(m -> !m.name.equals("fillNormal") && !m.name.equals("getVertexPos"));
        assert node.methods.size() == 2;
        var writer = new ClassWriter(0);
        node.accept(writer);
        write(args[0], hooks, writer.toByteArray());
    }
}
