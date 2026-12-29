import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Replay the pinned ModernFix constructor with the optional client hook. */
public final class WeaveCodecs {
    public static void main(String[] args) throws Exception {
        String target = "net.minecraft.world.level.block.state.StateDefinition";
        String resource = target.replace('.', '/') + ".class";
        var transform = OfflineMixin.start(args);
        boolean published = Boolean.getBoolean("published");
        boolean trial = args.length == 2;
        String hook = "com/cybersicilian/exile_core/mixin/compat/neoforge/StateCodecsMixin.class";
        assert ClassLoader.getSystemResource(hook).toString().contains("/exile_core.jar!/") == published;
        try (var in = ClassLoader.getSystemResourceAsStream(resource)) {
            var bytes = transform.transformClassBytes(target, target, in.readAllBytes());
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            int mapped = 0;
            int guards = 0, fast = 0, delayed = 0;
            for (var method : node.methods) {
                for (var op : method.instructions) {
                    if (method.name.equals("appendPropertyCodec") && op instanceof MethodInsnNode mappedCall
                            && mappedCall.name.contains("exile$mapState")) mapped++;
                    if (method.name.equals("<init>") && op instanceof MethodInsnNode call) {
                        if (call.name.contains("useArrayMap")) fast++;
                        if (call.name.contains("exile$delayCodec")) delayed++;
                    }
                    if (method.name.contains("exile$delayCodec") && op instanceof TypeInsnNode type
                            && type.getOpcode() == Opcodes.INSTANCEOF
                            && type.desc.equals("net/minecraft/world/level/block/Block")) {
                        // Only the positive fixture uses String owners instead of bootstrapping Minecraft.
                        type.desc = "java/lang/String";
                        guards++;
                    }
                }
            }
            assert mapped == (trial && !published ? 1 : 0);
            assert fast == 1 && delayed == (trial ? 1 : 0) && guards == delayed
                    : fast + "/" + delayed + "/" + guards;
            if (trial) {
                write("negative", resource, bytes);
                var writer = new ClassWriter(0);
                node.accept(writer);
                bytes = writer.toByteArray();
            }
            write(published ? "published" : trial ? "test" : "control", resource, bytes);
        }
    }

    private static void write(String folder, String resource, byte[] bytes) throws Exception {
        Path path = Path.of(folder, resource);
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }
}
