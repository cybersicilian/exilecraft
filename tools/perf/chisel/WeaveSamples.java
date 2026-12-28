import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;
import static java.util.Map.entry;

/** Keep the real selection loops and Scena's materialization. No live registries or item setup. */
class WeaveSamples {
    static final String root="com/cybersicilian/exile_core/";
    static final String mix=root+"mixin/compat/chiselsandbits/samples/";
    static final String api="mod/chiselsandbits/api/";
    static final String registry="com/communi/suggestu/scena/core/registries/";
    static final String delegate="com/communi/suggestu/scena/forge/platform/registry/delegates/ForgeRegistryPlatformDelegate";
    static final String util=api+"util/BlockInformationUtils";
    static final String item="mod/chiselsandbits/item/ChiseledBlockItem";
    static final String mapped="net/minecraft/core/MappedRegistry";
    static final String samples=root+"client/perf/ChiselSamples";
    static final String snapshot="mod/chiselsandbits/multistate/snapshot/SimpleSnapshot";
    static final SimpleRemapper rename=new SimpleRemapper(Map.ofEntries(
        entry(samples,"Samples"),entry(mix+"FrozenAccess","Frozen"),entry(mix+"DelegateAccess","Access"),
        entry("net/minecraft/core/Registry","Store"),entry("net/minecraft/core/DefaultedRegistry","Store"),
        entry("net/minecraft/core/registries/BuiltInRegistries","Builtins"),
        entry(registry+"IPlatformRegistry","Platform"),entry(registry+"IPlatformRegistryManager","Manager"),
        entry(delegate,"Delegate"),entry("net/minecraft/world/level/block/Block","Block"),
        entry("net/minecraft/world/level/block/state/BlockState","State"),entry("net/minecraft/world/item/ItemStack","Output"),
        entry("net/minecraft/util/RandomSource","Rng"),entry(api+"multistate/StateEntrySize","Entry"),
        entry(api+"blockinformation/BlockInformation","Info"),entry(api+"variant/state/IStateVariantManager","Variants"),
        entry(api+"chiseling/eligibility/IEligibilityManager","Eligibility"),entry(util,"Sampler"),entry(item,"Factory")));
    static IMixinTransformer transformer;
    static Path destination;
    static byte[] read(String name)throws Exception{
        try(var in=ClassLoader.getSystemResourceAsStream(name+".class")){return Objects.requireNonNull(in,name).readAllBytes();}
    }
    static ClassNode load(String name,boolean weave)throws Exception{
        byte[] bytes=read(name);
        String dotted=name.replace('/','.');
        if(weave)bytes=transformer.transformClassBytes(dotted,dotted,bytes);
        var n=new ClassNode();
        new ClassReader(bytes).accept(new ClassRemapper(n,rename),ClassReader.SKIP_DEBUG);
        return n;
    }
    static void emit(ClassNode n)throws Exception{
        var cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        n.accept(cw);
        Files.write(destination.resolve(n.name+".class"),cw.toByteArray());
    }
    static void delegate(boolean on)throws Exception{
        var host=load(delegate,on);
        if(on){
            assert host.interfaces.contains("Access");
            assert host.methods.stream().anyMatch(m->m.name.equals("exile$sampleRegistry")&&m.desc.equals("()LStore;"));
            var mc=load(mapped,true);
            assert mc.interfaces.contains("Frozen");
            assert mc.methods.stream().anyMatch(m->m.name.equals("exile$sampleRegistryFrozen")&&m.desc.equals("()Z"));
        }
        var shell=load("Delegate",false);
        shell.methods.removeIf(m->m.name.equals("getValues"));
        var values=host.methods.stream().filter(m->m.name.equals("getValues")).findFirst().orElseThrow();
        var calls=new ArrayList<String>();
        for(var x:values.instructions)if(x instanceof MethodInsnNode c)calls.add(c.name);
        assert calls.equals(List.of("stream","toList"));
        shell.methods.add(values);
        emit(shell);
    }
    static void sampler(boolean on)throws Exception{
        var host=load(util,on);
        var shell=load("Sampler",false);
        shell.methods.removeIf(m->m.name.equals("getRandomSupportedInformation"));
        int selected=0,redirected=0,other=0;
        for(var m:host.methods){
            if(m.name.equals("<init>"))continue;
            if(m.name.equals("getRandomSupportedInformation")){
                boolean single=m.desc.equals("(LRng;)LInfo;");
                if(single){m.access=ACC_STATIC|ACC_PUBLIC;selected++;}
                for(var x:m.instructions)if(x instanceof MethodInsnNode c){
                    if(c.name.contains("exile$sampleValues")){
                        assert single;
                        redirected++;
                    }
                    if(!single&&c.name.equals("getValues"))other++;
                }
                if(!single)continue;
            }else if(!m.name.contains("exile$")&&(m.access&ACC_SYNTHETIC)==0)continue;
            if(m.name.startsWith("lambda$getRandomSupportedInformation$"))continue;
            shell.methods.add(m);
        }
        assert selected==1&&other==1&&redirected==(on?4:0):List.of(selected,other,redirected);
        emit(shell);
    }
    static void factory(boolean on)throws Exception{
        var shell=load("Factory",false);
        shell.methods.removeIf(m->m.name.equals("make"));
        var host=load(item,on);
        var original=load(item,false);
        var existing=new HashSet<String>();
        for(var m:original.methods)existing.add(m.name+m.desc);
        int loops=0,handlers=0,scopes=0;
        for(var m:host.methods){
            boolean entry=m.name.equals("lambda$static$1")&&m.desc.equals("()LOutput;");
            if(!entry&&existing.contains(m.name+m.desc))continue;
            // Count calls. Mixin also names the supplier lambda after the wrapper.
            for(var x:m.instructions)if(x instanceof MethodInsnNode c){
                if(entry&&c.owner.equals("Factory")&&c.name.contains("exile$defaultSamples"))handlers++;
                if(c.owner.equals("Samples")&&c.name.equals("duringDefault"))scopes++;
            }
            for(var x:m.instructions.toArray())if(x instanceof TypeInsnNode n&&n.desc.equals(snapshot)&&x.getOpcode()==NEW){
                // Capture exactly the chosen list, before the unrelated serialization and components.
                while(m.instructions.getLast()!=x)m.instructions.remove(m.instructions.getLast());
                m.instructions.remove(x);
                m.instructions.add(new TypeInsnNode(NEW,"Output"));
                m.instructions.add(new InsnNode(DUP));
                m.instructions.add(new VarInsnNode(ALOAD,2));
                m.instructions.add(new MethodInsnNode(INVOKESPECIAL,"Output","<init>","(Ljava/util/List;)V",false));
                m.instructions.add(new InsnNode(ARETURN));
                loops++;
                break;
            }
            shell.methods.add(m);
        }
        assert loops==1&&handlers==(on?1:0)&&scopes==handlers:List.of(loops,handlers,scopes);
        var bridge=new MethodNode(ACC_STATIC,"make","()LOutput;",null,null);
        bridge.instructions.add(new MethodInsnNode(INVOKESTATIC,"Factory","lambda$static$1","()LOutput;",false));
        bridge.instructions.add(new InsnNode(ARETURN));
        shell.methods.add(bridge);
        emit(shell);
    }
    public static void main(String[] args)throws Exception{
        boolean on=args[0].equals("on");
        destination=Path.of(args[0]);
        if(on)transformer=OfflineMixin.start("samples.json");
        delegate(on);
        sampler(on);
        factory(on);
        var holder=load(samples,false);
        int guards=0;
        for(var m:holder.methods)for(var x:m.instructions)if(x instanceof LdcInsnNode l&&l.cst.equals(delegate.replace('/','.'))){
            l.cst="Delegate";
            guards++;
        }
        assert guards==1;
        emit(holder);
        System.out.println("PASS pinned delegate, overloads, sampler calls and factory "+args[0]);
    }
}
