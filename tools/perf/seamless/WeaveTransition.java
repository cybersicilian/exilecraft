import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;

final class WeaveTransition {
    private static ModFileInfo mod(String id,String version) {
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(id,version)));
    }

    public static void main(String[] args) throws Exception {
        String mode=args[0], key="seamless_loading_screen";
        boolean on=mode.equals("auto");
        if (mode.equals("off")) System.setProperty("exilecraft.optimize.caveSwap","false");
        var platform=mod("neoforge",mode.equals("platform") ? "21.1.268" : "21.1.267");
        LoadingModList.installed=mode.equals("absent") ? Map.of("neoforge",platform) :
            Map.of("neoforge",platform,key,mod(key,mode.equals("version") ? "2.2.2+1.21" : "2.2.1+1.21"));
        var transformer=OfflineMixin.start("transition.json","leave.json");
        for (String suffix : List.of("","$BlurHelper","leave")) {
            boolean leave=suffix.equals("leave");
            String name="com.minenash.seamless_loading_screen."+(leave?"OnLeaveHelper":"ScreenshotLoader"+suffix);
            String path=name.replace('.','/')+".class";
            try(var in=ClassLoader.getSystemResourceAsStream(path)) {
                byte[] original=in.readAllBytes();
                byte[] changed=transformer.transformClassBytes(name,name,original);
                var node=new ClassNode();
                new ClassReader(changed).accept(node,0);
                int count=0, safePath=0, capture=0, queue=0;
                for (var m:node.methods) for (var insn:m.instructions) {
                    if (!(insn instanceof MethodInsnNode call)) continue;
                    if (leave) {
                        if (call.name.contains("exile_compat$noFolderNoFile")) safePath++;
                        if (call.name.contains("exile$save") || call.name.contains("exile$capture")
                                || call.name.contains("exile$handoff")) count++;
                        // Observe the real downloaded image and hold the icon task until after disconnect.
                        if (call.owner.equals("net/minecraft/client/Screenshot") && call.name.equals("takeScreenshot")) {
                            call.owner="CheckLeave";
                            capture++;
                        }
                        if (call.owner.equals("net/minecraft/Util") && call.name.equals("ioPool")) {
                            call.owner="CheckLeave";
                            queue++;
                        }
                    }
                    if (call.name.contains("exile$reload") && m.name.equals("setup")
                            || call.name.contains("exile$prepare") && m.name.equals("use")
                            || call.name.contains("exile$track") && m.name.equals("setScreenshot")) count++;
                }
                assert count==(on ? leave?3:suffix.isEmpty()?1:2 : 0) : name+" hooks "+count;
                if (leave) {
                    assert safePath==1 && capture==1 && queue==1 : "leave hooks "+safePath+" "+capture+" "+queue;
                    var writer=new ClassWriter(0);
                    node.accept(writer);
                    changed=writer.toByteArray();
                }
                Path out=Path.of(mode,path);
                Files.createDirectories(out.getParent());
                Files.write(out,changed);
            }
        }
        System.out.println("PASS transition hooks "+mode);
    }
}
