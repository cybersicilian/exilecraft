import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

final class WeaveCapture {
    private static ModFileInfo mod(String id, String version) {
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, version)));
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        boolean on = mode.equals("auto");
        if (mode.equals("off")) System.setProperty("exilecraft.optimize.caveSwap", "false");
        LoadingModList.installed = Map.of(
            "neoforge", mod("neoforge", mode.equals("platform") ? "21.1.268" : "21.1.267"),
            "watut", mod("watut", mode.equals("version") ? "1.21.0-1.2.8" : "1.21.0-1.2.7"));
        String owner = "com/corosus/watut/client/screen/ScreenParticleRenderer";
        var transformer = OfflineMixin.start("capture.json");
        var name = owner.replace('/', '.');
        byte[] bytes;
        try (var in = ClassLoader.getSystemResourceAsStream(owner + ".class")) {
            bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
        }
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int hooks = 0, binds = 0, constructors = 0;
        for (var method : node.methods) for (var insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) continue;
            if (method.name.equals("setup")) {
                if (call.name.contains("exile$capture")) hooks++;
                if (call.owner.endsWith("/MainTarget") && call.name.equals("<init>")) constructors++;
            }
            if (method.name.equals("bind") && call.name.contains("exile$bind")) binds++;
        }
        assert hooks == (on ? 1 : 0) && binds == hooks && constructors == 2 - hooks;
        var out = Path.of(mode, owner + ".class");
        Files.createDirectories(out.getParent());
        Files.write(out, bytes);
        System.out.println("PASS WATUT constructor, bind and version gate " + mode);
    }
}
