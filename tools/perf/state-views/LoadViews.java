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
    private static final String FAST="malte0811.ferritecore.fastmap.FastMap";
    private static final String SHAPER="net.minecraft.client.renderer.block.BlockModelShaper";
    private static final String STATE="net/minecraft/world/level/block/state/BlockState";
    private static final String HELPER="com.cybersicilian.exile_core.client.perf.StateVariant";
    private final byte[] holder, builder, fast, shaper;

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
        var transformer=OfflineMixin.start("a.json","b.json","c.json",
                "modern.json","magic.json","culling.json","views.json");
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
        fast=transformer.transformClassBytes(FAST,FAST,read(FAST));
        var layout = new ClassNode();
        new ClassReader(fast).accept(layout,0);
        assert layout.methods.stream().anyMatch(m -> m.name.contains("exile$shareLayout"));
        boolean released=Boolean.getBoolean("test.published");
        shaper=transformer.transformClassBytes(SHAPER,SHAPER,read(SHAPER));
        var shaperNode=new ClassNode();
        new ClassReader(shaper).accept(shaperNode,0);
        assert shaperNode.methods.stream().anyMatch(m -> m.name.contains("cacheBlockModel"));
        assert shaperNode.interfaces.stream().anyMatch(i -> i.contains("BlockModelShaperAccessor"));
        boolean changed=shaperNode.methods.stream().flatMap(m->java.util.Arrays.stream(m.instructions.toArray()))
                .anyMatch(op->op instanceof MethodInsnNode c && c.owner.equals(HELPER.replace('.','/')));
        assert changed==(patch && !released);
        if (changed) {
            assert !StateViews.apply(shaperNode);
            for(int i=0;i<6;i++) {
                var copy=new ClassNode();
                new ClassReader(read(SHAPER)).accept(copy,0);
                for (var m:copy.methods) for (var op:m.instructions.toArray()) {
                    if (i==4 && m.name.equals("statePropertiesToString") && op instanceof IntInsnNode sep)
                        sep.operand=58;
                    if (i==5 && m.name.equals("getValue") && op instanceof MethodInsnNode label)
                        label.name="customName";
                    if (!(op instanceof MethodInsnNode call) || !call.name.equals("getValues")) continue;
                    switch(i) {
                        case 0 -> call.owner="foreign/BlockState";
                        case 1 -> call.desc="()Ljava/lang/Object;";
                        case 2 -> m.instructions.insert(call,new InsnNode(NOP));
                        case 3 -> ((MethodInsnNode)call.getNext()).name="custom";
                    }
                }
                assert !StateViews.apply(copy);
            }
        }
        if (released) {
            for (String name : List.of(StateViews.class.getName(), "com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin",
                    "com.cybersicilian.exile_core.mixin.compat.ferritecore.StateViewsMixin",
                    "com.cybersicilian.exile_core.mixin.compat.ferritecore.ViewFactoryMixin",
                    "com.cybersicilian.exile_core.mixin.compat.ferritecore.PropertyLayoutMixin")) {
                var origin=ClassLoader.getSystemResource(name.replace('.', '/')+".class");
                assert origin.toString().startsWith("jar:"+Path.of("exile_core.jar").toUri().toURL()+"!/") : origin;
            }
        }
    }

    private LoadViews(byte[] holder, byte[] builder, byte[] fast, byte[] shaper) {
        setDefaultAssertionStatus(true);
        this.holder=holder;
        this.builder=builder;
        this.fast=fast;
        this.shaper=shaper;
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

    // Use the actual transformed two-argument formatter. Substitute only our
    // isolated StateHolder subtype for BlockState, without bootstrapping registries.
    private static byte[] fixture(String name, byte[] bytes) {
        var n=new ClassNode();
        new ClassReader(bytes).accept(n,0);
        if (name.equals(SHAPER)) {
            n.fields.clear();
            n.interfaces.clear();
            n.methods.removeIf(m -> !m.name.equals("statePropertiesToString") && !m.name.equals("getValue")
                    && !(m.name.equals("stateToModelLocation") && m.desc.startsWith("(Lnet/minecraft/resources/")));
            assert n.methods.size()==3;
        }
        var w=new ClassWriter(0);
        n.accept(new org.objectweb.asm.commons.ClassRemapper(w,
                new org.objectweb.asm.commons.SimpleRemapper(STATE,"CheckViews")));
        return w.toByteArray();
    }

    @Override protected synchronized Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException {
        if(!name.startsWith(HOLDER) && !name.startsWith("CheckViews") && !name.equals(SHAPER) && !name.equals(HELPER)
                && !name.startsWith("malte0811.ferritecore.fastmap.")
                && !name.startsWith("malte0811.ferritecore.impl.")
                && !name.equals("malte0811.ferritecore.ducks.FastMapStateHolder"))
            return super.loadClass(name,resolve);
        var c=findLoadedClass(name);
        if(c==null) try {
            byte[] bytes=name.equals(HOLDER)?holder:name.equals(SETUP)?builder:name.equals(FAST)?fast:read(name);
            if(name.equals(SHAPER) || name.equals(HELPER) || name.startsWith("CheckViews"))
                bytes=fixture(name,name.equals(SHAPER)?shaper:bytes);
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
        boolean patch=!args[0].equals("stock");
        var loader=new LoadViews(patch);
        loader.probe().getMethod("main",String[].class).invoke(null,(Object)args);
        Files.write(Path.of(args[0]+".shaper"),loader.shaper);
        Files.write(Path.of(args[0]+".holder"),loader.holder);
        Files.write(Path.of(args[0]+".builder"),loader.builder);
        Files.write(Path.of(args[0]+".fast"),loader.fast);
        if (!args[0].equals("patch")) return;

        var stock=reload("stock");
        new LoadViews(stock.holder,loader.builder,loader.fast,loader.shaper).probe().getMethod("eager").invoke(null);
        new LoadViews(loader.holder,stock.builder,stock.fast,loader.shaper).probe().getMethod("eager").invoke(null);
        System.out.println("PASS both partial transformations use eager views");
        for (String operation:List.of("names","reads","mixed")) {
            var arms=new LinkedHashMap<String,java.lang.reflect.Method>();
            for (String arm:List.of("stock","published","patch")) {
                if (Files.exists(Path.of(arm+".fast")))
                    arms.put(arm,reload(arm).probe().getMethod(operation,int.class));
            }
            for(int percent:operation.equals("names") ? new int[]{0} : new int[]{0,25,100}) {
                int warmups=percent==0?10:3;
                for(int warm=0;warm<warmups;warm++) for(var m:arms.values()) m.invoke(null,percent);
                var order =new ArrayList<>(arms.keySet());
                for(int round=0;round<6;round++) {
                    for(String arm:order) {
                        long ns=(long)arms.get(arm).invoke(null,percent);
                        System.out.printf(Locale.ROOT,"%s %d %s %.3f%n",operation,percent,arm,ns/1e6);
                    }
                    Collections.reverse(order);
                    if (round%2==1) Collections.rotate(order,1);
                }
            }
        }
    }

    private static LoadViews reload(String arm) throws Exception {
        return new LoadViews(Files.readAllBytes(Path.of(arm+".holder")),Files.readAllBytes(Path.of(arm+".builder")),
                Files.readAllBytes(Path.of(arm+".fast")),Files.readAllBytes(Path.of(arm+".shaper")));
    }
}
