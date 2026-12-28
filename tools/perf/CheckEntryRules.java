import com.cybersicilian.exile_core.client.perf.LiteralRules;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/** Run the installed rule methods. Stand-ins cover only the registry and configuration APIs. */
public final class CheckEntryRules {
    static final String OUTER="net.mehvahdjukaar.every_compat.misc.HardcodedBlockType";
    static final String PENDING=OUTER+"$PendingBlockInfo";
    static final String MOON="net/mehvahdjukaar/moonlight/api/", EC="net/mehvahdjukaar/every_compat/";
    static final String TYPE="CheckEntryRules$Type", ENV="CheckEntryRules$Env";
    static final Map<String,String> STUBS=Map.of(
        MOON+"set/BlockType", TYPE, MOON+"set/wood/WoodType","CheckEntryRules$Wood",
        MOON+"set/leaves/LeavesType","CheckEntryRules$Leaf", "net/minecraft/resources/ResourceLocation", TYPE,
        "net/minecraft/world/level/block/Block", TYPE, MOON+"util/Utils", ENV, MOON+"platform/PlatHelper", ENV,
        EC+"configs/UnsafeDisablerConfigs", ENV, EC+"api/AbstractSimpleEntrySet", ENV);
    public static class Type {
        final String id;
        Type(String id) { this.id=id; }
        public Type getId() { return this; }
        public String getPath() { return id.substring(id.indexOf(':')+1); }
        public String getNamespace() { return id.substring(0,id.indexOf(':')); }
        public boolean isVanilla() { return id.startsWith("minecraft:"); }
        public String toString() { return id; }
    }
    public static final class Wood extends Type {
        public final Type log=this;
        Wood(String id) {super(id);}
    }
    public static final class Leaf extends Type { Leaf(String id){super(id);} }
    public static final class Env {
        public static boolean useDuplicationCheck, loaded;
        public static boolean isModLoaded(String id){return loaded;}
        public static Type getID(Type id){return id;}
        public static Supplier<List<String>> WOOD_TYPES_BLACKLIST, LEAVES_TYPES_BLACKLIST, BLOCKS_BLACKLIST, ENTRY_SETS_BLACKLIST;
        static void rules(List<String> wood, List<String> leaves, List<String> block, List<String> entry) {
            WOOD_TYPES_BLACKLIST=()->wood;
            LEAVES_TYPES_BLACKLIST=()->leaves;
            BLOCKS_BLACKLIST=()->block;
            ENTRY_SETS_BLACKLIST=()->entry;
        }
        static void fixture(Path dir) throws Exception {
            rules(Files.readAllLines(dir.resolve("woodtype")),Files.readAllLines(dir.resolve("leavestype")),
                Files.readAllLines(dir.resolve("block")),Files.readAllLines(dir.resolve("entryset")));
        }
    }
    // Both registration methods bind the first predicate to slot 5, the last to argument 0.
    // A changed method reference or reordered block filter would make literal comparisons unsafe.
    static void assertReceivers(ClassNode node) {
        int paths=0;
        for (var m:node.methods) {
            boolean wood=m.name.equals("isWoodBlockAlreadyRegistered");
            if (!wood && !m.name.equals("isLeavesBlockAlreadyRegistered")) continue;
            List<Integer> slots=new ArrayList<>();
            int last=-1;
            for (var ins:m.instructions) {
                if (ins instanceof VarInsnNode var && var.getOpcode()==Opcodes.ALOAD) last=var.var;
                if (ins instanceof InvokeDynamicInsnNode call && call.name.equals("test")) {
                    var target=(Handle)call.bsmArgs[1];
                    assert target.getOwner().equals("java/lang/String") && target.getName().equals("matches")
                            && target.getDesc().equals("(Ljava/lang/String;)Z") : target;
                    slots.add(last);
                }
            }
            assert slots.equals(List.of(5,wood?7:6,0)) : slots;
            paths++;
        }
        assert paths==2;
    }

    static final class Runner extends ClassLoader {
        final MethodHandle wood,leaves;
        final List<MethodHandle> pending=new ArrayList<>();
        final MethodHandle factory;
        Runner(IMixinTransformer transformer,int modes) throws Throwable {
            super(CheckEntryRules.class.getClassLoader());
            Class<?> outer=define(OUTER,(modes&1)!=0 ? transformer:null);
            Class<?> block=define(PENDING,(modes&2)!=0 ? transformer:null);
            var methods=MethodHandles.publicLookup();
            wood=methods.findStatic(outer,"isWoodBlockAlreadyRegistered",MethodType.methodType(Boolean.class,String.class,String.class,Wood.class,String.class));
            leaves=methods.findStatic(outer,"isLeavesBlockAlreadyRegistered",MethodType.methodType(Boolean.class,String.class,String.class,Leaf.class,String.class));
            factory=methods.findStatic(block,"of",MethodType.methodType(block,String.class,String.class,String.class,String.class)).asType(MethodType.methodType(Object.class,String.class,String.class,String.class,String.class));
            for(String test:List.of("isForSupportedModId","isForWoodTypeNamespace","isForWoodTypeFullId","isForBlockName"))
                pending.add(methods.findVirtual(block,test,MethodType.methodType(boolean.class,String.class)).asType(MethodType.methodType(boolean.class,Object.class,String.class)));
        }
        private Class<?> define(String name,IMixinTransformer transform) throws Exception {
            byte[] b;
            try (var in=getResourceAsStream(name.replace('.','/')+".class")) {b=in.readAllBytes();}
            if(transform!=null)b=transform.transformClassBytes(name,name,b);
            var node=new ClassNode();
            new ClassReader(b).accept(node,0);
            if (transform==null && name.equals(OUTER)) assertReceivers(node);
            int hooks=0;
            for(var m:node.methods)for(var ins:m.instructions)if(ins instanceof MethodInsnNode call &&
                call.owner.endsWith("/client/perf/LiteralRules"))++hooks;
            if(hooks!=(transform==null?0:name.equals(PENDING)?1:2))throw new AssertionError("Hook count "+name+" "+hooks);
            var writer=new ClassWriter(0);
            node.accept(new ClassRemapper(writer,new SimpleRemapper(STUBS)));
            b=writer.toByteArray();
            return defineClass(name,b,0,b.length);
        }
        Boolean call(Row row) throws Throwable {
            if(row.kind instanceof Wood w)return (Boolean)wood.invokeExact(row.entry,row.block,w,row.source);
            return (Boolean)leaves.invokeExact(row.entry,row.block,(Leaf)row.kind,row.source);
        }
    }
    record Row(String entry,String block,Type kind,String source){}
    static String outcome(Runner runner,Row row) {
        try { return String.valueOf(runner.call(row)); } catch (NullPointerException|java.util.regex.PatternSyntaxException expected) {
            return expected.getClass().getSimpleName();
        } catch(Throwable t){throw new AssertionError(t);}
    }
    static long check(List<Runner> modes,Row[] rows) {
        long total=0;
        for (var row:rows) {
            String result=outcome(modes.getFirst(),row);
            for(var r:modes.subList(1,modes.size()))if(!outcome(r,row).equals(result))throw new AssertionError(row);
            total++;
        }
        return total;
    }
    static Row[] rows(int size) {
        String[] ids={"minecraft:oak","burnt:sooty_spruce","quark:azalea","dtquark:tree","vampirism:dark_spruce","minecraft:bamboo","gardens_of_the_dead:whistlecane","minecraft:cherry","marvelous_menagerie:calamites","twilightforest:mangrove","mine:oak_1"};
        String[] sources={"mcwfurnitures","mcwfences","biomesoplenty","chipped","quark","dawnoftimebuilder","mod","refurbished_furniture","snifferent"};
        String[] blocks={"shelf","chair","oak_glass_pane","hollow_calamites_log","torch","fancy_fence","table","oak_planks","poplar_shelf","axe"};
        Row[] rows=new Row[size];
        Random rand=new Random(7186);
        for(int i=0;i<size;i++){
            String id=ids[rand.nextInt(ids.length)], source=sources[rand.nextInt(sources.length)], block=blocks[rand.nextInt(blocks.length)];
            rows[i]=new Row(source+":"+block,block,(i%5==0)?new Leaf(id):new Wood(id),source);
        }
        return rows;
    }
    static int checkPredicates(List<Runner> modes) throws Throwable {
        List<String> inputs=Arrays.asList("","a","a.b","x:y","1/ABC-_","a\n","ß","é","oak_fence","é:oak","fancy_fence","X",null);
        List<String> expressions=Arrays.asList("","a","a.b","x:y","1/ABC-_",".*","\\w+_fence","ß","é","a|b","oak","fence","^x","(?i)x","(","[a-z]","^$","\\\\",null);
        // Dots, groups, invalid patterns and nulls must still reach the supplied implementation.
        for (String rule:expressions) {
            boolean[] used={false};
            boolean same=LiteralRules.forName("a.b",p->{ used[0]=true; return true; }).test(rule);
            boolean plain=rule!=null && rule.matches("[A-Za-z0-9_:/-]*");
            assert used[0]!=plain && same==(!plain || "a.b".equals(rule));
        }
        int count=0;
        for(var text:inputs)for(var expression:expressions)for(int k=0;k<4;k++){
            String before=null;
            for(var r:modes){
                String result;
                try {
                    Object rec=(Object)r.factory.invokeExact(text,text,text,text);
                    result=Boolean.toString((boolean)r.pending.get(k).invokeExact(rec,expression));
                }catch(NullPointerException|java.util.regex.PatternSyntaxException e){result=e.getClass().getName();}
                if(before!=null&&!before.equals(result))throw new AssertionError(k+" "+text+" "+expression);
                before=result;
            }
            count++;
        }
        return count;
    }
    static int exercise(Runner runner,Row[] rows)throws Throwable {
        int hash=17;
        for(var row:rows) {
            var value=runner.call(row);
            hash=31*hash+(value==null?0:value?1:2);
        }
        return hash;
    }
    public static void main(String[] args)throws Throwable {
        Path config=Path.of(args[0]);
        var tx=OfflineMixin.start("entry.json");
        var modes=List.of(new Runner(null,0),new Runner(tx,1),new Runner(tx,3));
        int predicates=checkPredicates(modes);
        var cases=rows(300);
        long n=0;
        for(boolean switches:List.of(true,false)){
            Env.loaded=switches;
            Env.useDuplicationCheck=switches;
            Env.fixture(config);
            n+=check(modes,cases);
            for(List<String> test:List.of(List.of("never:here","a.b","(foo|bar)",".*","["),List.of("quark:.*","minecraft:.*","x"),List.of("bad["),Arrays.asList("no",null),List.<String>of())){
                var empty=List.<String>of();
                Env.rules(test,test,empty,empty);n+=check(modes,cases);
                Env.rules(empty,empty,test,empty);n+=check(modes,cases);
                Env.rules(empty,empty,empty,test);n+=check(modes,cases);
            }
        }
        System.out.printf("PASS %d stock predicate and exception cases, %d combined rule cases%n",predicates,n);
        Env.fixture(config);
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        var input=rows(Integer.parseInt(args[1]));
        long tid=Thread.currentThread().threadId();
        for(var r:modes)exercise(r,cases);
        int expected=exercise(modes.getLast(),input);
        for(int index : new int[]{0,1,2,2,1,0,1,2,0}){
            long a=bean.getThreadAllocatedBytes(tid);
            long start=System.nanoTime();
            int hash=exercise(modes.get(index),input);
            long end=System.nanoTime();
            long bytes=bean.getThreadAllocatedBytes(tid)-a;
            if(hash!=expected)throw new AssertionError("changed registration decisions");
            System.out.printf(Locale.ROOT,"mode=%d n=%d bytes=%d ms=%.3f hash=%08x%n", index,input.length,bytes,(end-start)/1e6,hash);
        }
    }
}
