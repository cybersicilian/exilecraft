import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

public final class WeaveHull {
    public static void main(String[] args) throws Exception {
        LoadingModList.expected = "create_submarine";
        LoadingModList.file = new ModFileInfo(List.of(CheckOptimizationOptions.mod("create_submarine", "3.4.8")));
        var transformer = OfflineMixin.start("hull.json");
        for (var suffix : List.of("config.HullStrengthConfig", "network.HullConfigSyncPayload")) {
            var name = "com.maxenonyme.createsubmarine.submarine." + suffix;
            var resource = name.replace('.', '/') + ".class";
            try (var in = WeaveHull.class.getResourceAsStream("/" + resource)) {
                var bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                assert node.methods.stream().anyMatch(m -> m.name.contains("exile$")) != args[0].equals("stock") : name;
                var path = Path.of(args[0], resource);
                Files.createDirectories(path.getParent());
                Files.write(path, bytes);
            }
        }
    }
}
