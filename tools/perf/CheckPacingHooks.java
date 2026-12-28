import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

public class CheckPacingHooks {
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("pacing.json");
        for (var name : new String[]{"net.minecraft.client.Minecraft",
                "net.minecraft.client.Options","net.minecraft.client.renderer.LevelRenderer",
                "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager"}) {
            var node = new ClassNode();
            try (var in=ClassLoader.getSystemResourceAsStream(name.replace('.','/')+".class")) {
                new ClassReader(transformer.transformClassBytes(name,name,in.readAllBytes())).accept(node,0);
            }
            int hits=0;
            for (var m:node.methods) {
                if (!java.util.Set.of("getFramerateLimit","updateChunks","getEffectiveRenderDistance",
                        "buildPlayerInformation","calculateParticleLevel").contains(m.name)) continue;
                for (var op:m.instructions)
                    if (op instanceof MethodInsnNode call && call.name.contains("exile$")) hits++;
            }
            assert hits==(name.endsWith("Options") ? 2 : 1) : name+" hits="+hits;
            System.out.println("PASS "+name+" hooks="+hits);
        }
    }
}
