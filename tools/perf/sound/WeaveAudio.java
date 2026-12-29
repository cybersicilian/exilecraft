import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;

final class WeaveAudio {
    public static void main(String[] args) throws Exception {
        String mode=args[0], key="neoforge";
        if (mode.equals("off")) System.setProperty("exilecraft.optimize.soundSizes","false");
        var release=CheckOptimizationOptions.mod(key, mode.equals("version")?"21.1.268":"21.1.267");
        LoadingModList.installed=mode.equals("absent")?Map.of():Map.of(key,new ModFileInfo(List.of(release)));
        var transformer=OfflineMixin.start("audio.json");
        for (String type:List.of("SoundBufferLibrary","ChunkedSampleByteBuf")) {
            String name="net.minecraft.client.sounds."+type;
            String path=name.replace('.','/')+".class";
            try(var in=ClassLoader.getSystemResourceAsStream(path)) {
                byte[] bytes=in.readAllBytes();
                boolean library=type.equals("SoundBufferLibrary");
                if (library) bytes=transformer.transformClassBytes(name,name,bytes);
                var node=new ClassNode();
                new ClassReader(bytes).accept(node,0);
                int count=0;
                for (var m:node.methods) for (var insn:m.instructions) {
                    if (!(insn instanceof MethodInsnNode call)) continue;
                    if (library && call.name.contains("exile$size")) {
                        if (m.name.contains("exile$size")) continue;
                        assert m.name.equals("lambda$getCompleteBuffer$0");
                        count++;
                    }
                    if (!library && call.owner.equals("org/lwjgl/BufferUtils") && call.name.equals("createByteBuffer")) {
                        // Count real direct calls and sizes before delegating to LWJGL unchanged.
                        call.owner="com/cybersicilian/exile_core/client/perf/CheckAudio";
                        count++;
                    }
                }
                assert count==(library?(mode.equals("auto")?1:0):3) : name+" "+count;
                var writer=new ClassWriter(0);
                node.accept(writer);
                Path out=Path.of(mode,path);
                Files.createDirectories(out.getParent());
                Files.write(out,writer.toByteArray());
            }
        }
        System.out.println("PASS audio hook "+mode);
    }
}
