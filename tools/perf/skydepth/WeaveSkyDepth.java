import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

final class WeaveSkyDepth {
    static final String CLIENT = "com/hollingsworth/arsnouveau/client/";

    static byte[] read(String name) throws Exception {
        try (var in = ClassLoader.getSystemResourceAsStream(CLIENT + name + ".class")) {
            return in.readAllBytes();
        }
    }

    public static void main(String[] args) throws Exception {
        String name = (CLIENT + "SkyTextureHandler").replace('/', '.');
        var transformer = OfflineMixin.start("sky.json");
        var bytes = transformer.transformClassBytes(name, name, read("SkyTextureHandler"));
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int tracked = 0, gates = 0, transitions = 0, writes = 0, clears = 0;
        for (var method : node.methods) for (var op : method.instructions) {
            if (!(op instanceof MethodInsnNode call)) continue;
            if (method.name.equals("setupRenderTarget") && call.name.contains("exile_compat$trackSky")) tracked++;
            if (method.name.contains("exile_compat$onlyForSkyWeave") && call.name.equals("beforeSky")) transitions++;
            if (!method.name.equals("renderSky")) continue;
            if (call.name.contains("exile_compat$onlyForSkyWeave")) gates++;
            if (call.owner.endsWith("/TextureTarget") && call.name.equals("bindWrite")) {
                assert gates == 1;
                writes++;
            }
            if (call.owner.endsWith("/RenderSystem") && call.name.equals("clear")) {
                assert writes == 1 && call.getPrevious().getPrevious() instanceof IntInsnNode mask && mask.operand == 16640;
                clears++;
            }
        }
        assert tracked == 1 && gates == 1 && transitions == 1 && writes == 1 && clears == 1;
        var registry = new ClassNode();
        new ClassReader(read("registry/ShaderRegistry")).accept(registry, 0);
        int reads = 0;
        for (var method : registry.methods) for (var op : method.instructions) {
            if (op instanceof FieldInsnNode f && f.name.equals("skyRenderTarget")) {
                assert f.getNext() instanceof MethodInsnNode call && call.name.equals("getColorTextureId");
                reads++;
            }
        }
        assert reads == 1;
        var path = Path.of("woven", CLIENT + "SkyTextureHandler.class");
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
        System.out.println("PASS sky setup, gate, depth clear and color sampler");
    }
}
