import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class WeaveGrid {
    public static void main(String... args) throws Exception {
        var t = OfflineMixin.start("grid.json");
        for (var simple : new String[]{"IndexMerger","BitSetDiscreteVoxelShape"}) {
            var name="net.minecraft.world.phys.shapes."+simple;
            var res=name.replace('.','/')+".class";
            try (var in=ClassLoader.getSystemResourceAsStream(res)) {
                byte[] raw=in.readAllBytes();
                var orig=new ClassNode();
                new ClassReader(raw).accept(orig,0);
                var woven=new ClassNode();
                new ClassReader(t.transformClassBytes(name,name,raw)).accept(woven,0);
                System.out.println(name+" "+woven.interfaces+" methods "+orig.methods.size()+" => "+woven.methods.size());
                assert woven.interfaces.stream().anyMatch(x->x.contains("/GridJoin$"));
                Path normal=Path.of("gridwoven",res);
                Files.createDirectories(normal.getParent());
                var writer=new ClassWriter(0);
                woven.accept(writer);
                Files.write(normal,writer.toByteArray());
                if (simple.equals("BitSetDiscreteVoxelShape")) {
                    assert woven.methods.stream().anyMatch(x->x.name.contains("exile$join"));
                    var ref=orig.methods.stream().filter(m->m.name.equals("join")).findFirst().orElseThrow();
                    ref.name="originalJoin";
                    woven.methods.add(ref);
                    Path withReference=Path.of("testout",res);
                    Files.createDirectories(withReference.getParent());
                    writer=new ClassWriter(0);
                    woven.accept(writer);
                    Files.write(withReference,writer.toByteArray());
                }
            }
        }
    }
}
