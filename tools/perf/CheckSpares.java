import com.cybersicilian.exile_core.client.perf.SpareBuffers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

public class CheckSpares {
    private static final String SODIUM = "net.caffeinemc.mods.sodium.client.";

    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("spare.json");
        for (String name : List.of(SODIUM + "gl.arena.GlBufferArena", SODIUM + "render.chunk.region.RenderRegionManager")) {
            try (var stream = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                var out = new ClassNode();
                new ClassReader(transformer.transformClassBytes(name,name,stream.readAllBytes())).accept(out,0);
                var hits = new ArrayList<String>();
                for (var m : out.methods) {
                    for (var op : m.instructions) {
                        if (op instanceof MethodInsnNode call && call.name.contains("exile$")) hits.add(m.name);
                        if (m.name.contains("exile$") && op instanceof FieldInsnNode f) hits.add(f.name);
                    }
                }
                if (name.endsWith("GlBufferArena")) assert hits.containsAll(List.of("freeBuffers","freeBufferCount")) : hits;
                else assert hits.containsAll(List.of("uploadResults","delete")) : hits;
                System.out.println(name + " " + hits);
            }
        }
        for (int bits=0; bits<256; bits++) for (long budget : new long[]{0,12,64,100_000}) {
            Long[] slots = new Long[8];
            var deleted = new ArrayList<Long>();
            long total=0;
            for(int i=0;i<8;i++) if ((bits & (1<<i))!=0) {
                slots[i]=1L<<i;
                total+=slots[i];
            }
            int count=SpareBuffers.trim(slots,budget,Long::longValue,deleted::add);
            var kept=Arrays.stream(slots).filter(java.util.Objects::nonNull).toList();
            assert kept.size()==count;
            long bytes=kept.stream().mapToLong(x->x).sum();
            assert bytes<=budget && bytes+deleted.stream().mapToLong(x->x).sum()==total;
            assert SpareBuffers.trim(slots,0,Long::longValue,deleted::add)==0;
            assert deleted.stream().distinct().count()==Integer.bitCount(bits);
            assert deleted.size()==Integer.bitCount(bits);
        }
        System.out.println("1024 spare-list and shutdown cases passed");
    }
}
