import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class WeaveTurns {
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("turns.json","lithium-shapes.json");
        LithiumShapes.weave(transformer);
        String provider = "voltaic/common/block/voxelshapes/VoxelShapeProvider";
        for (String name : new String[]{provider,
                "electrodynamics/common/block/voxelshapes/ElectrodynamicsVoxelShapes",
                "nuclearscience/common/block/voxelshapes/NuclearScienceVoxelShapes"}) {
            var resource = name + ".class";
            try(var stream = ClassLoader.getSystemResourceAsStream(resource)){
                byte[] bytes = stream.readAllBytes();
                boolean weave = name.equals(provider);
                if (weave) bytes = transformer.transformClassBytes(name.replace('/','.'), name.replace('/','.'), bytes);
                var node=new ClassNode();
                new ClassReader(bytes).accept(node,0);
                int calls=0, batches=0;
                for (var method:node.methods) for(var insn:method.instructions) {
                    if (!(insn instanceof MethodInsnNode m)) continue;
                    if (weave && m.name.contains("exile$turns")) calls++;
                    if (weave && m.owner.endsWith("/QuarterTurn") && m.name.equals("tryTurn")) batches++;
                    if (m.owner.equals("net/minecraft/world/level/block/Block") && m.name.equals("box"))
                        m.owner="TurnCheck";
                    if (!weave && m.owner.equals(provider) && m.name.equals("createDirectional")) {
                        m.owner="TurnCheck";
                        calls++;
                    }
                }
                System.out.println(name+" "+calls);
                assert weave ? calls==1 && batches==1 : calls>0;
                var writer=new ClassWriter(0);
                node.accept(writer);
                Path out=Path.of(weave?"woven":"input",resource);
                Files.createDirectories(out.getParent());
                Files.write(out,writer.toByteArray());
            }
        }
    }
}
