import java.lang.reflect.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/** Offline only. Load the entire fastmap package together, as in CheckShapeCaches. */
public final class WeaveKeys extends ClassLoader {
    private final IMixinTransformer t;
    WeaveKeys(boolean enabled) throws Exception {
        t=enabled?OfflineMixin.start("keys.json"):null;
    }
    @Override protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!name.startsWith("malte0811.ferritecore.fastmap.") && !name.equals("CheckKeys"))
            return super.loadClass(name,resolve);
        var existing=findLoadedClass(name);
        if(existing!=null)return existing;
        var res=name.replace('.','/')+".class";
        try(var in=getResourceAsStream(res)) {
            var bytes=in.readAllBytes();
            if(name.equals("malte0811.ferritecore.fastmap.FastMap") && t!=null) {
                bytes=t.transformClassBytes(name,name,bytes);
                var node=new ClassNode();
                new ClassReader(bytes).accept(node,0);
                int count=0;
                for(var m:node.methods)for(var i:m.instructions)
                    if(i instanceof MethodInsnNode a && a.name.contains("exile$shareLayout"))count++;
                if(count!=1)throw new AssertionError(count);
            }
            var result=defineClass(name,bytes,0,bytes.length);
            if(resolve)resolveClass(result);
            return result;
        }catch(java.io.IOException ex){throw new ClassNotFoundException(name,ex);}
    }
    public static void main(String[] args) throws Exception {
        var loader=new WeaveKeys(args[0].equals("shared"));
        loader.setDefaultAssertionStatus(true);
        var clazz=loader.loadClass("CheckKeys");
        clazz.getMethod("main",String[].class).invoke(null,(Object)args);
    }
}
