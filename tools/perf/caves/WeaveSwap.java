import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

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
        for (var owner : new String[]{"GameRenderer","LevelRenderer"}) {
            String renderer="net.minecraft.client.renderer."+owner;
            try (var in=ClassLoader.getSystemResourceAsStream(renderer.replace('.', '/')+".class")) {
                var node=new ClassNode();
                new ClassReader(transformer.transformClassBytes(renderer,renderer,in.readAllBytes())).accept(node,0);
                String method=owner.equals("GameRenderer") ? "loadBlurEffect" : "initOutline";
                int calls=0;
                for (var m:node.methods) for (var insn:m.instructions) {
                    if (insn instanceof MethodInsnNode call && call.name.contains("exile$screenEffect")) {
                        if (!m.name.equals(method)) throw new AssertionError(m.name);
                        calls++;
                    }
                }
                if (calls!=1) throw new AssertionError(owner+" hook count "+calls);
                System.err.println("PASS "+owner+"."+method);
            }
        }
        countAllocations();
    }

    /** Only the pixel checks load this overlay. Leave physical measurements uninstrumented. */
    private static void countAllocations() throws Exception {
        String file = "com/mojang/blaze3d/pipeline/RenderTarget.class";
        var type = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(file)) {
            new ClassReader(in).accept(type, 0);
        }
        var method = type.methods.stream().filter(m -> m.name.equals("createBuffers")
                && m.desc.equals("(IIZ)V")).findFirst().orElseThrow();
        var probe = new InsnList();
        probe.add(new VarInsnNode(Opcodes.ILOAD, 1));
        probe.add(new VarInsnNode(Opcodes.ILOAD, 2));
        probe.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "CheckCaveGL", "allocation", "(II)V", false));
        method.instructions.insert(probe);
        var out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(out);
        Path path = Path.of("count", file);
        Files.createDirectories(path.getParent());
        Files.write(path, out.toByteArray());
    }
}
