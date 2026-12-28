import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Transform the installed targets, then test those classes first on a fresh JVM's classpath. */
final class WeaveAtlasRows {
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("rows.json");
        for (String name : List.of("net.minecraft.client.renderer.texture.SpriteLoader",
                "net.fabricmc.fabric.impl.renderer.SpriteFinderImpl",
                "appeng.thirdparty.fabric.SpriteFinderImpl", "guideme.scene.export.SpriteFinder")) {
            for (String suffix : name.endsWith("SpriteLoader") ? List.of("") : List.of("", "$Node")) {
                String cls = name + suffix;
                String resource = cls.replace('.', '/') + ".class";
                try (var stream = ClassLoader.getSystemResourceAsStream(resource)) {
                    byte[] src = stream.readAllBytes();
                    byte[] dst = transformer.transformClassBytes(cls, cls, src);
                    if (Arrays.equals(src, dst)) throw new AssertionError(cls);
                    var file = Path.of("woven", resource);
                    Files.createDirectories(file.getParent());
                    Files.write(file, dst);
                    System.out.println("Wove " + cls);
                }
            }
        }
    }
}
