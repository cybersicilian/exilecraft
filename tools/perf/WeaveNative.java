import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Verify the actual injection sites, including Sodium's optional constructor hook, without initializing GL. */
public final class WeaveNative {
    private static void check(byte[] bytes, String method, String... handlers) {
        var cls = new ClassNode();
        new ClassReader(bytes).accept(cls, 0);
        for (String handler : handlers) {
            int calls = 0;
            for (var m : cls.methods) {
                if (!method.equals(m.name)) continue;
                for (var insn : m.instructions) {
                    if (insn instanceof MethodInsnNode call && cls.name.equals(call.owner)
                            && call.name.contains("exile$" + handler)) calls++;
                }
            }
            if (calls != 1) throw new AssertionError(cls.name + "." + method + " " + handler + " calls=" + calls);
            System.out.println("PASS " + cls.name + "." + method + " " + handler);
        }
    }

    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("native-core.json", "native-tinkers.json");
        for (var name : List.of("net.minecraft.client.renderer.texture.SpriteLoader",
                "net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers",
                "slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier$TrimArmorTexture")) {
            try (var stream = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                if (stream == null) throw new AssertionError("Missing " + name);
                byte[] bytes = transformer.transformClassBytes(name, name, stream.readAllBytes());
                if (name.endsWith("SpriteLoader")) {
                    check(bytes, "loadAndStitch", "compactSprites");
                    check(bytes, "stitch", "firstMipLimit", "deferWornInlays");
                } else if (name.endsWith("ChunkBuildBuffers")) {
                    check(bytes, "<init>", "initialScratch");
                } else check(bytes, "create", "wornInlay");
            }
        }
    }
}
