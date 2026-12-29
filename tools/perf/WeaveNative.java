import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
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
        var transformer = OfflineMixin.start("native-core.json", "native-tinkers.json",
                "native-sodium.json");
        // Replay the actual renderer's transparent RGB fill, mip filtering and stitcher.
        String texture = "net.minecraft.client.renderer.texture.";
        for (var name : List.of("com.mojang.blaze3d.platform.NativeImage", texture + "SpriteContents",
                texture + "MipmapGenerator", texture + "Stitcher$Holder")) {
            var file = Path.of("patched", name.replace('.', '/') + ".class");
            try (var stream = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                var original = stream.readAllBytes();
                byte[] bytes;
                if (name.endsWith("$Holder")) {
                    // Apply the public class access from ModernFix's access transformer.
                    var cls = new ClassNode();
                    new ClassReader(original).accept(cls, 0);
                    cls.access |= Opcodes.ACC_PUBLIC;
                    var writer = new ClassWriter(0);
                    cls.accept(writer);
                    bytes = writer.toByteArray();
                } else {
                    bytes = transformer.transformClassBytes(name, name, original);
                    if (java.util.Arrays.equals(bytes, original)) throw new AssertionError("Missing hook " + name);
                }
                Files.createDirectories(file.getParent());
                Files.write(file, bytes);
            }
        }
        for (var name : List.of("net.minecraft.client.renderer.texture.SpriteLoader",
                "net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers",
                "slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier$TrimArmorTexture")) {
            try (var stream = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                if (stream == null) throw new AssertionError("Missing " + name);
                byte[] bytes = transformer.transformClassBytes(name, name, stream.readAllBytes());
                if (name.endsWith("SpriteLoader")) {
                    check(bytes, "loadAndStitch", "compactSprites", "deferWornInlays");
                    check(bytes, "stitch", "firstMipLimit");
                } else if (name.endsWith("ChunkBuildBuffers")) {
                    check(bytes, "<init>", "initialScratch");
                } else check(bytes, "create", "wornInlay");
            }
        }
    }
}
