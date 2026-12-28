import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

final class LithiumShapes {
    static int expose(int flags) {
        return (flags & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC;
    }
    static void weave(IMixinTransformer transformer) throws Exception {
        String root = "net.minecraft.world.phys.shapes.";
        for (String simple:List.of("IndexMerger","VoxelShape","Shapes","CubePointRange","CubeVoxelShape")) {
            String name = root + simple, res = name.replace('.','/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(res)) {
                var node = new ClassNode();
                new ClassReader(in.readAllBytes()).accept(node,0);
                // The 3 shape entries of Lithium's NeoForge access transformer.
                if (simple.equals("IndexMerger")) node.access = expose(node.access);
                for (var f : node.fields) if (simple.equals("VoxelShape") && f.name.equals("shape"))
                    f.access = expose(f.access);
                for (var m : node.methods) if (simple.equals("Shapes") && m.name.equals("findBits") && m.desc.equals("(DD)I"))
                    m.access = expose(m.access);
                var cw = new ClassWriter(0);
                node.accept(cw);
                byte[] result = transformer.transformClassBytes(name,name,cw.toByteArray());
                var verified = new ClassNode();
                new ClassReader(result).accept(verified,0);
                System.out.println(simple+" methods "+node.methods.size()+" -> "+verified.methods.size());
                if (simple.equals("Shapes")) {
                    var pool = new String(result,java.nio.charset.StandardCharsets.ISO_8859_1);
                    assert pool.contains("LithiumDoublePairList") && pool.contains("VoxelShapeSimpleCube");
                }
                var out = Path.of("input",res);
                Files.createDirectories(out.getParent());
                Files.write(out,result);
            }
        }
    }
}
