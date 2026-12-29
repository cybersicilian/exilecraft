import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class WeaveMultipart {
    static ModFileInfo mod(String name, boolean pinned) {
        String version = name.equals("ferritecore") ? "7.0.3" : "5.28.0+mc1.21.1";
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(name, pinned ? version : "1.0")));
    }

    static void flags(boolean trial) {
        var plugin = new CompatMixinPlugin();
        for (int i = 0; i < 32; i++) {
            boolean compact = (i & 1) != 0, shared = (i & 2) != 0, enabled = (i & 4) != 0;
            System.setProperty("exilecraft.compact", Boolean.toString(compact));
            System.setProperty("exilecraft.experiment.shared", Boolean.toString(shared));
            System.setProperty("exilecraft.experiment.multipartIndex", Boolean.toString(enabled));
            LoadingModList.installed = Map.of("ferritecore", mod("ferritecore", (i & 8) != 0),
                    "modernfix", mod("modernfix", (i & 16) != 0));
            for (var hook : List.of("MultipartIndexMixin", "MultipartReloadMixin"))
                assert plugin.shouldApplyMixin("unused", "com.cybersicilian.exile_core.mixin.compat.ferritecore." + hook)
                        == ((compact || shared) && enabled && (i & 24) == 24);
        }
        System.clearProperty("exilecraft.experiment.shared");
        System.setProperty("exilecraft.experiment.multipartIndex", Boolean.toString(trial));
    }

    public static void main(String[] args) throws Exception {
        boolean trial = args[0].equals("trial");
        flags(trial);
        var transformer = OfflineMixin.start("base.json", "trial.json");
        String model = "net.minecraft.client.resources.model.MultiPartBakedModel";
        String pool = "malte0811.ferritecore.impl.Deduplicator";
        for (var name : List.of(model, model + "$Builder", pool, pool + "$1")) {
            var file = name.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(file)) {
                var bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                if (name.equals(model)) assert node.methods.stream().anyMatch(m -> m.name.contains("redirectCacheGet"));
                if (name.equals(model + "$Builder")) {
                    int creates = 0;
                    for (var method : node.methods) for (var op : method.instructions)
                        if (op instanceof MethodInsnNode call && call.owner.equals(pool.replace('.', '/'))
                                && call.name.equals("makeMultipartModel")) creates++;
                    assert creates == 1;
                }
                if (name.startsWith(pool)) {
                    String marker = name.equals(pool) ? "exile$multipartModel" : "exile$multipartReload";
                    assert node.methods.stream().anyMatch(m -> m.name.contains(marker)) == trial;
                }
                Path path = Path.of(args[0], file);
                Files.createDirectories(path.getParent());
                Files.write(path, bytes);
            }
        }
    }
}
