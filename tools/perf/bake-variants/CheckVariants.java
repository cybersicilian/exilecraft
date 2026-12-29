import com.google.common.collect.ImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

public final class CheckVariants extends ClassLoader {
    private static final String OWNER = "org.embeddedt.modernfix.neoforge.dynresources.ModelLocationBuilder";
    private static final String KEY = "net.minecraft.client.resources.model.ModelResourceLocation";
    private static final String BLOCK = "net/minecraft/world/level/block/Block";
    private static final String STATE = "net/minecraft/world/level/block/state/BlockState";
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();

    private CheckVariants(ClassLoader parent) { super(parent); }
    private Class<?> define(String name, byte[] bytes) { return defineClass(name,bytes,0,bytes.length); }
    private static byte[] bytes(String name) throws Exception {
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.','/') + ".class")) {
            return in.readAllBytes();
        }
    }
    private static final class Axis extends Property<String> {
        final List<String> choices;
        Axis(String name, List<String> choices) {
            super(name,String.class);
            this.choices=choices;
        }
        public Collection<String> getPossibleValues() { return choices; }
        public String getName(String value) { return value; }
        public Optional<String> getValue(String name) { return choices.contains(name)?Optional.of(name):Optional.empty(); }
        @Override public boolean equals(Object other) {
            return other instanceof Axis a && super.equals(a) && choices.equals(a.choices);
        }
        @Override public int generateHashCode() { return super.generateHashCode()*31+choices.hashCode(); }
    }
    private record Grid(ResourceLocation id, Map<Axis,String> axes) {
        static Grid from(String line) {
            var fields=line.split("\t");
            var axes=new LinkedHashMap<Axis,String>();
            for (int i=1;i<fields.length;i++) {
                var parts=fields[i].split("=",2);
                var options=ImmutableList.copyOf(parts[1].split("[|]"));
                axes.put(new Axis(parts[0],options),options.getFirst());
            }
            return new Grid(ResourceLocation.parse(fields[0]),axes);
        }
        int count() {
            int n=1;
            for (var axis:axes.keySet()) n=Math.multiplyExact(n,axis.choices.size());
            return n;
        }
    }
    private static Map<Axis,String> values;
    public static Map<Axis,String> values() { return values; }

    // Keep the original property handling, Guava product, resource location constructor
    // and Set writes. Supply just block.defaultBlockState().getValues() from the fixture.
    private static Class<?> builder(ClassLoader parent, byte[] bytes, boolean patch) throws Exception {
        var node=new ClassNode();
        new ClassReader(bytes).accept(node,ClassReader.EXPAND_FRAMES);
        var m=node.methods.stream().filter(x->x.name.equals("generateForBlock")).findFirst().orElseThrow();
        new Analyzer<>(new BasicVerifier()).analyze(node.name,m);
        int sources=0, hooks=0;
        for (var op:m.instructions.toArray()) {
            if (!(op instanceof MethodInsnNode call)) continue;
            if (call.owner.equals(node.name) && call.name.contains("exile$reuse")) hooks++;
            if (!call.owner.equals(STATE) || !call.name.equals("getValues")) continue;
            var state=(MethodInsnNode)op.getPrevious();
            var load=(VarInsnNode)state.getPrevious();
            assert state.owner.equals(BLOCK) && state.name.equals("defaultBlockState");
            assert load.getOpcode()==ALOAD && load.var==2 && call.desc.equals("()Ljava/util/Map;");
            m.instructions.remove(load);
            m.instructions.remove(state);
            m.instructions.set(call,new MethodInsnNode(INVOKESTATIC,"CheckVariants","values",call.desc,false));
            sources++;
        }
        assert sources==1 && hooks==(patch?1:0) : node.methods.stream().map(x->x.name).toList();
        var out=new ClassWriter(0);
        node.accept(out);
        var loader=new CheckVariants(parent);
        var owner=loader.define(OWNER,out.toByteArray());
        String data=OWNER+"$PropertyData";
        loader.define(data,bytes(data));
        return owner;
    }

    private static final class Run {
        final Object owner;
        final MethodHandle generate;
        Run(Class<?> type) throws Exception {
            owner=type.getConstructor().newInstance();
            var method=Arrays.stream(type.getMethods()).filter(m->m.getName().equals("generateForBlock"))
                    .findFirst().orElseThrow();
            generate=LOOKUP.unreflect(method).bindTo(owner).asType(
                    MethodType.methodType(void.class,Set.class,Object.class,ResourceLocation.class));
        }
        void add(Set<Object> set, Grid grid) throws Throwable {
            values=grid.axes;
            generate.invokeExact(set,(Object)null,grid.id);
        }
        int remaining() throws Exception {
            var f=owner.getClass().getDeclaredField("exile$remaining");
            f.setAccessible(true);
            return f.getInt(owner);
        }
    }
    private record Sample(Set<Object> set, long allocated, long cpu, int cached) {}
    private static Sample replay(Class<?> type,List<Grid> rows,int size,boolean patch) throws Throwable {
        var thread=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        long before=thread.getCurrentThreadAllocatedBytes(), start=thread.getCurrentThreadCpuTime();
        var run=new Run(type);
        var keys=new ObjectLinkedOpenHashSet<Object>(size);
        for (var grid:rows) run.add(keys,grid);
        long time=thread.getCurrentThreadCpuTime()-start, allocated=thread.getCurrentThreadAllocatedBytes()-before;
        assert keys.size()==size : keys.size();
        return new Sample(keys,allocated,time,patch ? 8192-run.remaining() : 0);
    }
    private static void same(Set<Object> a, Set<Object> b, MethodHandle variant) throws Throwable {
        assert a.size()==b.size();
        var it=b.iterator();
        for (var key:a) {
            var other=it.next();
            assert key!=other && key.equals(other) : key+" "+other;
            assert variant.invoke(key)==variant.invoke(other);
        }
        assert !it.hasNext();
    }
    private static void edgeCases(Class<?> stock,Class<?> patch,MethodHandle variant) throws Throwable {
        var original=new Run(stock);
        var trial=new Run(patch);
        assert trial.remaining()==8192;
        var expected=new LinkedHashSet<>();
        var actual=new LinkedHashSet<>();
        for (String s:List.of("empty","one\ta=X","two\ta=A|B\tb=1|2","twice\ta=A|B\tb=1|2",
                "order\tb=1|2\ta=A|B","reverse\ta=B|A\tb=1|2","same\ta=A|a","two\ta=A|B\tb=1|2")) {
            var grid=Grid.from("test:"+s);
            original.add(expected,grid);
            trial.add(actual,grid);
            original.add(expected,grid);
            trial.add(actual,grid);
        }
        assert trial.remaining()==8192-14 : trial.remaining();
        for(String s:List.of("wide\ta="+"q".repeat(257)+"|b", "many\tp=0|1"
                +java.util.stream.IntStream.range(1,12).mapToObj(i->"\tp"+i+"=0|1").reduce("",String::concat))) {
            var grid=Grid.from("test:"+s);
            original.add(expected,grid);
            trial.add(actual,grid);
            original.add(expected,grid);
            trial.add(actual,grid);
        }
        assert trial.remaining()==8192-14;
        same(expected,actual,variant);
        var limited=new Run(patch);
        for (var grid:filler(5,11)) {
            original.add(expected,grid);
            limited.add(actual,grid);
            original.add(expected,grid);
            limited.add(actual,grid);
        }
        assert limited.remaining()==0 && new Run(patch).remaining()==8192;
        same(expected,actual,variant);
        var collisions=new Run(patch);
        assert "k=an".hashCode()=="k=c0".hashCode();
        for (String s:List.of("an","an","c0","c0","an")) {
            var grid=Grid.from("test:hash_"+s+"\tk="+s+"|no");
            original.add(expected,grid);
            collisions.add(actual,grid);
        }
        assert collisions.remaining()==8192-4;
        same(expected,actual,variant);
        var small=new Run(patch);
        for (var grid:filler(520,1)) {
            small.add(actual,grid);
            small.add(actual,grid);
            original.add(expected,grid);
        }
        assert small.remaining()==8192-512*2;
        same(expected,actual,variant);
        System.out.println("PASS empty, singleton, reordered axes and values, duplicates, hash collisions, fallback, limits and scope");
    }

    private static List<Grid> filler(int count,int axes) {
        var out=new ArrayList<Grid>();
        for (int i=0;i<count;i++) {
            var key=new StringBuilder("test:limit"+i);
            for (int j=0;j<axes;j++) key.append("\tp").append(i).append('_').append(j).append("=0|1");
            out.add(Grid.from(key.toString()));
        }
        return out;
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckVariants.class.desiredAssertionStatus()) throw new AssertionError();
        LoadingModList.installed=Map.of("modernfix",new ModFileInfo(List.of(
                CheckOptimizationOptions.mod("modernfix","5.28.0+mc1.21.1"))));
        System.setProperty("exilecraft.compact","true");
        System.setProperty("exilecraft.experiment.bakeVariants","true");
        var transformer=OfflineMixin.start("pool.json","variants.json");
        var common=new CheckVariants(CheckVariants.class.getClassLoader());
        var key=common.define(KEY,transformer.transformClassBytes(KEY,KEY,bytes(KEY)));
        var variant=LOOKUP.findVirtual(key,"variant",MethodType.methodType(String.class));
        var stock=builder(common,bytes(OWNER),false);
        var patch=builder(common,transformer.transformClassBytes(OWNER,OWNER,bytes(OWNER)),true);
        edgeCases(stock,patch,variant);
        var rows=Files.readAllLines(Path.of("grids")).stream().map(Grid::from).toList();
        var prefilled=filler(5,11);
        for(var grid:filler(5,11)) prefilled.add(new Grid(ResourceLocation.parse("late:"+grid.id.getPath()),grid.axes));
        prefilled.addAll(rows);
        compare("generated",rows,stock,patch,variant);
        compare("late",prefilled,stock,patch,variant);
        var unique=filler(768,4);
        replay(stock,unique,12288,false);
        compare("unique",unique,stock,patch,variant);
    }

    private static void compare(String label, List<Grid> rows, Class<?> stock, Class<?> patch,
                                MethodHandle variant) throws Throwable {
        int size=rows.stream().mapToInt(Grid::count).sum();
        for (boolean first:new boolean[]{false,true}) {
            System.gc();
            var a=replay(first?patch:stock,rows,size,first);
            var b=replay(first?stock:patch,rows,size,!first);
            same(a.set,b.set,variant);
            var control=first?b:a;
            var trial=first?a:b;
            System.out.printf(Locale.ROOT,"%s patchFirst=%s keys=%d cached=%d allocated=%d/%d savedMiB=%.2f cpuMs=%.2f/%.2f%n",
                    label,first,size,trial.cached,control.allocated,trial.allocated,(control.allocated-trial.allocated)/1048576.0,
                    control.cpu/1e6,trial.cpu/1e6);
            assert trial.cached>=0 && trial.cached<=8192;
            if (!label.equals("unique")) assert control.allocated>trial.allocated;
        }
    }
}
