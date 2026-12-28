import com.cybersicilian.exile_core.client.perf.StatePermutation;
import com.google.common.collect.ImmutableList;
import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

public class WeaveCompression extends ClassLoader {
    private static final String FAST="malte0811.ferritecore.fastmap.FastMap";
    private final org.spongepowered.asm.mixin.transformer.IMixinTransformer transformer;
    WeaveCompression() throws Exception { transformer=OfflineMixin.start("compression.json"); }

    private byte[] weave(String name,String token) throws Exception {
        try(var in=getResourceAsStream(name.replace('.','/')+".class")) {
            var bytes=transformer.transformClassBytes(name,name,in.readAllBytes());
            var node=new ClassNode();
            new ClassReader(bytes).accept(node,0);
            int found=0;
            for(var m:node.methods) for(var op:m.instructions)
                if(op instanceof MethodInsnNode call && call.name.contains(token) && !m.name.contains("mixinextras$bridge")) found++;
            assert found==1 : name+" "+token+" "+found;
            System.out.println("PASS woven "+name);
            return bytes;
        }
    }

    @Override protected synchronized Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException {
        if (!name.startsWith("malte0811.ferritecore.fastmap.") && !name.equals("CheckKeys")
                && !name.equals("MatrixProbe")) return super.loadClass(name,resolve);
        var existing=findLoadedClass(name);
        if(existing!=null) return existing;
        try(var in=getResourceAsStream(name.replace('.','/')+".class")) {
            byte[] bytes=name.equals(FAST)?weave(name,"pack"):in.readAllBytes();
            var result=defineClass(name,bytes,0,bytes.length);
            if(resolve) resolveClass(result);
            return result;
        } catch (Exception e) { throw new ClassNotFoundException(name,e); }
    }

    public static void main(String[] args) throws Exception {
        var loader=new WeaveCompression();
        loader.setDefaultAssertionStatus(true);
        loader.weave("net.minecraft.world.level.block.state.StateDefinition","exile$packDefinition");
        loader.weave("net.minecraft.client.renderer.texture.TextureAtlasSprite","exile$stream");
        loader.weave("net.minecraft.client.renderer.texture.SimpleTexture","exile$compress");
        loader.loadClass("MatrixProbe").getMethod("run").invoke(null);
        for(int n:new int[]{63,64,256,257,1536,65536,65537}) {
            var states=ImmutableList.copyOf(java.util.stream.IntStream.range(0,n).mapToObj(i->new Object()).iterator());
            var rows=new ArrayList<>(states);
            Collections.shuffle(rows,new Random(n));
            var packed=StatePermutation.pack(states,rows);
            assert (packed!=rows)==(n>=64 && n<=65536);
            for(int i=0;i<n;i++) assert packed.get(i)==rows.get(i);
            rows.set(n-1,rows.get(0));
            assert StatePermutation.pack(states,rows)==rows;
            rows.set(n-1,null);
            assert StatePermutation.pack(states,rows)==rows;
        }
        System.out.println("PASS permutation boundaries, collisions, missing states and sparse fallback");
    }
}
