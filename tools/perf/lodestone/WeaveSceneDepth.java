import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

final class WeaveSceneDepth {
    private static ModFileInfo mod(String id, String version) {
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, version)));
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        boolean on = mode.equals("auto");
        if (mode.equals("off")) System.setProperty("exilecraft.optimize.caveSwap", "false");
        LoadingModList.installed = Map.of(
            "neoforge", mod("neoforge", mode.equals("platform") ? "21.1.268" : "21.1.267"),
            "lodestone", mod("lodestone", mode.equals("version") ? "1.8.3" : "1.8.2"));
        String owner = "team/lodestar/lodestone/handlers/LodestoneRenderHandler";
        var transformer = OfflineMixin.start("scene.json");
        var name = owner.replace('/', '.');
        byte[] bytes;
        try (var in = ClassLoader.getSystemResourceAsStream(owner + ".class")) {
            bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
        }
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int hooks = 0, depth = 0, diffuse = 0, frames = 0;
        for (var method : node.methods) for (var op : method.instructions) {
            if (!(op instanceof MethodInsnNode call)) continue;
            if (method.name.equals("setupDepthBuffer") && call.name.contains("exile$sceneDepth")) hooks++;
            if (method.name.equals("render") && call.name.equals("copyDepthBuffer")) frames++;
            if (!method.name.equals("updateUniforms")) continue;
            if (call.name.equals("getDepthTextureId")) {
                assert call.getPrevious() instanceof FieldInsnNode field && field.name.equals("LODESTONE_DEPTH_CACHE");
                depth++;
            }
            if (call.name.equals("getColorTextureId")) {
                assert call.getPrevious() instanceof MethodInsnNode prev && prev.name.equals("getMainRenderTarget");
                diffuse++;
            }
        }
        assert hooks == (on ? 1 : 0) && depth == 1 && diffuse == 1 && frames == 1;
        var out = Path.of(mode, owner + ".class");
        Files.createDirectories(out.getParent());
        Files.write(out, bytes);
        System.out.println("PASS Lodestone sampler sources and version gate " + mode);
    }
}
