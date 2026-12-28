import com.cybersicilian.exile_core.compat.StateViews;
import java.util.*;
import java.nio.file.*;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

public final class LoadViews extends ClassLoader {
    private static final String HOLDER="net.minecraft.world.level.block.state.StateHolder";
    private static final String SETUP="malte0811.ferritecore.impl.StateHolderImpl";
    private final byte[] holder, builder;

    private static byte[] read(String name) throws Exception {
        try(var in=ClassLoader.getSystemResourceAsStream(name.replace('.','/')+".class")) {
            return in.readAllBytes();
        }
    }

    LoadViews(boolean patch) throws Exception {
        setDefaultAssertionStatus(true);
        LoadingModList.installed = Map.of("ferritecore",new ModFileInfo(List.of(
                CheckOptimizationOptions.mod("ferritecore","7.0.3"))));
        System.setProperty("exilecraft.compact","true");
        System.setProperty("exilecraft.experiment.stateViews",Boolean.toString(patch));
        var transformer=OfflineMixin.start("a.json","b.json","c.json","views.json");
        var result=transformer.transformClassBytes(HOLDER,HOLDER,read(HOLDER));
        var node = new ClassNode();
        new ClassReader(result).accept(node,0);
        assert node.methods.stream().anyMatch(m -> m.name.equals("exile$stateView$first")) == patch;
        assert node.methods.stream().anyMatch(m -> m.name.equals("accessories$owner"));
        assert node.methods.stream().anyMatch(m -> m.name.equals("getOwner"));
        if(!patch) {
            for(int i=0;i<6;i++) {
                var n=new ClassNode();
                new ClassReader(result).accept(n,0);
                var f=n.fields.stream().filter(x->x.name.equals("values")).findFirst().orElseThrow();
                var m=n.methods.stream().filter(x->x.name.equals("getValue")).findFirst().orElseThrow();
                switch (i) {
                    case 0 -> f.access=ACC_PUBLIC;
                    case 1 -> f.desc="Ljava/util/Map;";
                    case 2 -> n.interfaces.clear();
                    case 3 -> n.methods.stream().filter(x->x.name.equals("populateNeighbours")).findFirst()
                            .orElseThrow().instructions.insert(new InsnNode(NOP));
                    case 5 -> n.methods.stream().filter(x->x.name.equals("replacePropertyMap")).findFirst()
                            .orElseThrow().instructions.insert(new InsnNode(NOP));
                    case 4 -> m.instructions.insert(new FieldInsnNode(GETFIELD,n.name,f.name,f.desc));
                }
                assert !StateViews.apply(n);
                assert n.methods.size()==node.methods.size() && (f.access & ACC_VOLATILE)==0;
            }
            assert StateViews.apply(node);
        }
        assert !StateViews.apply(node);
        holder=result;
        var raw=read(SETUP);
        var builderBytes=transformer.transformClassBytes(SETUP,SETUP,raw);
        var factory=new ClassNode();
        new ClassReader(builderBytes).accept(factory,0);
        assert factory.methods.stream().anyMatch(m->m.name.equals("exile$stateView$make"))==patch;
        if (!patch) {
            var changed=new ClassNode();
            new ClassReader(raw).accept(changed,0);
            for (var m:changed.methods) for(var op:m.instructions)
                if(op instanceof MethodInsnNode call && call.owner.endsWith("/FastMapEntryMap")) call.desc="()V";
            assert !StateViews.factory(changed);
            assert StateViews.factory(factory);
        }
        assert !StateViews.factory(factory);
        builder=setup(builderBytes);
    }

    private LoadViews(byte[] holder, byte[] builder) {
        setDefaultAssertionStatus(true);
        this.holder=holder;
        this.builder=builder;
    }

    // Keep the original FerriteCore builder and replace only its game-config queries.
    private static byte[] setup(byte[] bytes) throws Exception {
        var node=new ClassNode();
        new ClassReader(bytes).accept(node,0);
        int checks=0;
        for(var m:node.methods) for(var op:m.instructions.toArray()) {
            if(op instanceof FieldInsnNode f && f.owner.endsWith("/FerriteConfig")) {
                var query=(MethodInsnNode)f.getNext();
                assert query.name.equals("isEnabled") && query.desc.equals("()Z");
                int flag=switch (f.name) {
                    case "COMPACT_FAST_MAP","PROPERTY_MAP" -> ICONST_1;
                    case "POPULATE_NEIGHBOR_TABLE" -> ICONST_0;
                    default -> throw new AssertionError(f);
                };
                m.instructions.remove(query);
                m.instructions.set(f,new InsnNode(flag));
                checks++;
            }
        }
        assert checks==3;
        var w=new ClassWriter(0);
        node.accept(w);
        return w.toByteArray();
    }

    @Override protected synchronized Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException {
        if(!name.startsWith(HOLDER) && !name.equals(SETUP) && !name.startsWith("CheckViews"))
            return super.loadClass(name,resolve);
        var c=findLoadedClass(name);
        if(c==null) try {
            byte[] bytes=name.equals(HOLDER)?holder:name.equals(SETUP)?builder:read(name);
            c=defineClass(name,bytes,0,bytes.length);
        } catch(Exception e) { throw new ClassNotFoundException(name,e); }
        if(resolve)resolveClass(c);
        return c;
    }

    private Class<?> probe() throws Exception {
        return loadClass("CheckViews");
    }

    public static void main(String[] args) throws Exception {
        if (!LoadViews.class.desiredAssertionStatus()) throw new AssertionError("use -ea");
        boolean patch=args[0].equals("patch");
        var loader=new LoadViews(patch);
        loader.probe().getMethod("main",String[].class).invoke(null,(Object)args);
        if (!patch) {
            Files.write(Path.of("stock.holder"),loader.holder);
            Files.write(Path.of("stock.builder"),loader.builder);
            return;
        }
        var stock=new LoadViews(Files.readAllBytes(Path.of("stock.holder")),Files.readAllBytes(Path.of("stock.builder")));
        new LoadViews(stock.holder,loader.builder).probe().getMethod("eager").invoke(null);
        new LoadViews(loader.holder,stock.builder).probe().getMethod("eager").invoke(null);
        System.out.println("PASS both partial transformations use eager views");
        var control=stock.probe().getMethod("reads",int.class);
        var trial=loader.probe().getMethod("reads",int.class);
        for(int percent:new int[]{0,25,100}) {
            for(int warm=0;warm<3;warm++) {
                control.invoke(null,percent);
                trial.invoke(null,percent);
            }
            for (var test:List.of(control,trial,trial,control,trial,control,control,trial)) {
                long ns=(long)test.invoke(null,percent);
                System.out.printf(Locale.ROOT,"opened=%d%% %s readsMs=%.2f%n",percent,test==control?"stock":"patch",ns/1e6);
            }
        }
    }
}
