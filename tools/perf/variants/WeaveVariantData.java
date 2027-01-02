import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Transform the actual model parser and the pinned ModernFix MultiVariant resolver in isolation. */
public final class WeaveVariantData {
    public static void main(String[] args) throws Exception {
        var tx = OfflineMixin.start("resolver.json", "variant-data.json");
        for (String model : List.of("BlockModelDefinition$Deserializer", "MultiVariant", "MultiVariant$Deserializer")) {
            String name = "net.minecraft.client.renderer.block.model." + model;
            String path = name.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(path)) {
                byte[] old = in.readAllBytes();
                byte[] result = tx.transformClassBytes(name, name, old);
                if (Arrays.equals(old, result)) throw new AssertionError("Missing hook " + name);
                Path file = Path.of("woven", path);
                Files.createDirectories(file.getParent());
                Files.write(file, result);
            }
        }
    }
}
