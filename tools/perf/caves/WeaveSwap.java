import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Put the transformed Minecraft class ahead of the game JAR in the hidden GL fixture. */
public final class WeaveSwap {
    public static void main(String[] args) throws Exception {
        String name = "net.minecraft.client.renderer.PostChain";
        String file = name.replace('.', '/') + ".class";
        var transformer = OfflineMixin.start("swap.json");
        try (var in = ClassLoader.getSystemResourceAsStream(file)) {
            byte[] stock = in.readAllBytes();
            byte[] bytes = transformer.transformClassBytes(name, name, stock);
            if (Arrays.equals(stock, bytes)) throw new AssertionError("missing swap hook");
            Path path = Path.of("swap", file);
            Files.createDirectories(path.getParent());
            Files.write(path, bytes);
        }
    }
}
