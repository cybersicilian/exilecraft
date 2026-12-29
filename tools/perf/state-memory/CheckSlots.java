import com.cybersicilian.exile_core.client.perf.StateSlots;
import com.cybersicilian.exile_core.compat.StateTraitLayout;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.management.ManagementFactory;
import java.lang.ref.SoftReference;
import java.util.*;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.FutureTask;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Actual 30-mixin layout and instruction check, then isolated row publication and cost probes. */
public class CheckSlots {
    private static final String[] SLOTS={"mfix$model","framedblocks$cache","moreculling$cullingShapesByFace"};
    private static final String[] READ={"model","frame","faces"};
    private static final String ROW="com/cybersicilian/exile_core/client/perf/StateSlots";
    private static ClassNode copy(ClassNode node) {
        var out=new ClassNode();
        node.accept(out);
        return out;
    }

    private static void verify(ClassNode original,ClassNode changed) throws Exception {
        assert !StateTraitLayout.Slots.apply(changed);
        assert changed.fields.stream().noneMatch(f->List.of(SLOTS).contains(f.name));
        for (int i=0;i<original.methods.size();i++) {
            var m=changed.methods.get(i);
            if ((m.access & (ACC_NATIVE|ACC_ABSTRACT))==0)
                new Analyzer<>(new BasicVerifier()).analyze(changed.name,m);
            var expected=new ArrayList<String>();
            for(var op:original.methods.get(i).instructions)
                if(op instanceof FieldInsnNode f && f.owner.equals(original.name)) {
                    int slot=List.of(SLOTS).indexOf(f.name);
                    if(slot>=0) expected.add(f.getOpcode()==GETFIELD?READ[slot]:"write"+slot);
                }
            var actual=new ArrayList<String>();
            for(var op:m.instructions) {
                if(op instanceof FieldInsnNode f) assert !List.of(SLOTS).contains(f.name);
                if(!(op instanceof MethodInsnNode c) || !c.owner.equals(ROW)) continue;
                if (c.name.equals("bind") || c.name.equals("shared")) {
                    assert m.name.equals("<clinit>");
                } else if (c.name.equals("write")) {
                    actual.add("write"+(c.getPrevious().getOpcode()-ICONST_0));
                } else actual.add(c.name);
            }
            assert actual.equals(expected) : m.name;
        }
    }

    static void check(Map<String,ClassNode> nodes,ClassNode original) throws Exception {
        for (String name:SLOTS) {
            var broken=copy(original);
            broken.fields.stream().filter(f->f.name.equals(name)).findFirst().orElseThrow().access=ACC_PUBLIC;
            assert !StateTraitLayout.Slots.apply(broken);
            assert broken.fields.stream().noneMatch(f->f.name.startsWith("exile$slot"));
        }
        for (var name:List.of("mfix$getModel","framedblocks$getCache","moreculling$initShapeCache")) {
            var broken=copy(original);
            broken.methods.stream().filter(m->m.name.equals(name)).findFirst().orElseThrow().name="changed";
            assert !StateTraitLayout.Slots.apply(broken);
        }
        var broken=copy(original);
        broken.fields.removeIf(f->f.name.equals("exile_compat$stale"));
        assert !StateTraitLayout.Slots.apply(broken);
        for (String suffix:List.of("EMPTY_OCCLUSION_SHAPES","FULL_BLOCK_OCCLUSION_SHAPES")) {
            for (boolean field:new boolean[]{false,true}) {
                var missing=copy(original);
                String source="moreculling$"+suffix;
                if (field) missing.fields.removeIf(f->f.name.equals(source));
                else for (var m:missing.methods) for (var op:m.instructions)
                    if(op instanceof FieldInsnNode f && op.getOpcode()==PUTSTATIC && f.name.equals(source)) f.name="other";
                assert !StateTraitLayout.Slots.apply(missing);
                assert missing.fields.stream().noneMatch(f->f.name.startsWith("exile$slot"));
            }
        }
        var sparse=copy(original);
        new com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin().postApply(
                original.name.replace('/','.'),sparse,
                "com.cybersicilian.exile_core.mixin.compat.neoforge.StateSlotsMixin",null);
        new SlotExecution().check(sparse);
        verify(original,sparse);
        var layouts=new HashMap<>(nodes);
        layouts.put(sparse.name,sparse);
        long alone=CheckTraits.size(layouts);
        CheckTraits.checkViewFlag(layouts,alone);
        assert StateTraitLayout.apply(sparse);
        CheckTraits.verify(sparse);
        long both=CheckTraits.size(layouts);
        CheckTraits.checkViewFlag(layouts,both);
        assert alone==120 && both==80 : alone+"/"+both;
        concurrent();
        long active=Sizes.size(EMPTY);
        assert active==24;
        System.out.printf(Locale.ROOT,"PASS cache sites, 11 bypasses, races, layouts %d/%d, row=%d bytes%n",alone,both,active);
        for (int count:new int[]{0,74196,250000,500000,1000000})
            System.out.printf(Locale.ROOT,"extra rows=%d net=%.3f MiB%n",count,(2405090*8-(count+2)*active)/1048576.0);
        time();
    }

    private static final VoxelShape[] DEFAULT=new VoxelShape[6];
    private static final StateSlots EMPTY=StateSlots.shared(DEFAULT);
    private static final StateSlots FULL=StateSlots.shared(new VoxelShape[6]);
    private static final class Trial {
        private volatile StateSlots exile$slots;
        private static final VarHandle FIELD;
        static {
            try { FIELD=StateSlots.bind(MethodHandles.lookup()); }
            catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
        }
        void write(int i,Object value) { StateSlots.write(this,value,FIELD,EMPTY,FULL,i); }
        Object model() {
            var reference=StateSlots.model(exile$slots);
            return reference==null?null:reference.get();
        }
        VoxelShape[] faces() { return StateSlots.faces(exile$slots); }
    }

    private static void concurrent() throws Exception {
        var state=new Trial();
        assert state.model()==null && state.faces()==null && StateSlots.frame(state.exile$slots)==null;
        state.write(2,DEFAULT);
        state.write(1,null);
        assert state.exile$slots==EMPTY;
        var model=new Object();
        var ref=new SoftReference<>(model);
        var frame=new Object();
        var faces=new VoxelShape[6];
        var values=new Object[]{ref,frame,faces};
        var defaults=new Object[]{null,null,DEFAULT};
        var solid=new Object[]{null,null,FULL.faces()};
        var barrier=new CyclicBarrier(4);
        var tasks=new ArrayList<FutureTask<Void>>();
        for(int i=0;i<3;i++) {
            int slot=i;
            var task=new FutureTask<Void>(()->{
                for(int j=0;j<512;j++) {
                    barrier.await(5,java.util.concurrent.TimeUnit.SECONDS);
                    state.write(slot,(j%2==0?values:j%4==1?solid:defaults)[slot]);
                    barrier.await(5,java.util.concurrent.TimeUnit.SECONDS);
                }
                return null;
            });
            tasks.add(task);
            Thread.startVirtualThread(task);
        }
        for(int j=0;j<512;j++) {
            barrier.await(5,java.util.concurrent.TimeUnit.SECONDS);
            barrier.await(5,java.util.concurrent.TimeUnit.SECONDS);
            if(j%2==0) {
                assert state.model()==model && state.faces()==faces && StateSlots.frame(state.exile$slots)==frame;
                assert StateSlots.model(state.exile$slots)==ref;
            } else assert state.exile$slots==(j%4==1?FULL:EMPTY);
        }
        for(var task:tasks) task.get();
        state.write(2,FULL.faces());
        state.write(0,ref);
        ref.clear();
        state.write(1,frame);
        state.write(1,null);
        assert state.exile$slots!=FULL && StateSlots.model(state.exile$slots)==ref;
        state.write(0,null);
        assert state.exile$slots==FULL;
        ref=new SoftReference<>(model);
        state.write(0,ref);
        state.write(2,faces);
        ref.clear();
        state.write(1,frame);
        assert state.model()==null && StateSlots.model(state.exile$slots)==ref;
        state.write(0,null);
        assert state.faces()==faces && StateSlots.frame(state.exile$slots)==frame;
        state.write(2,DEFAULT);
        state.write(1,null);
        assert state.exile$slots==EMPTY;
    }

    private static final class Original {
        volatile SoftReference<?> model;
        Object frame;
        VoxelShape[] faces=DEFAULT;
        Object model() { var r=model; return r==null?null:r.get(); }
    }
    private static volatile int sink;
    private static int read(Original[] stock,Trial[] patch,boolean changed) {
        int count=0;
        for(int j=0;j<128;j++) {
            if(changed) {
                for(var state:patch) if(state.model()!=null && state.faces().length==6) count++;
            } else {
                for(var state:stock) if(state.model()!=null && state.faces.length==6) count++;
            }
        }
        sink=count;
        return count;
    }
    public static void main(String[] args) { time(); }
    // Same writer and same count of references. An equal but distinct array must
    // force private rows. Time the clear only, including volatile publication.
    private static void sharedRows() {
        var states=new Trial[65536];
        var privateFaces=FULL.faces().clone();
        Object model=new Object();
        for(int i=0;i<states.length;i++) states[i]=new Trial();
        var clock=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        if(!clock.isThreadAllocatedMemorySupported() || !clock.isThreadAllocatedMemoryEnabled())
            throw new IllegalStateException("Thread allocation counters required");
        int[] counts=new int[2];
        long[][] elapsed=new long[2][10], allocated=new long[2][10];
        for(int round=-6;round<10;round++) for(int offset=0;offset<2;offset++) {
            int mode=(round+offset)&1;
            var faces=mode==0?privateFaces:FULL.faces();
            for(var state:states) {
                state.write(2,faces);
                state.write(0,new SoftReference<>(model));
            }
            long before=clock.getCurrentThreadAllocatedBytes(), start=clock.getCurrentThreadCpuTime();
            for(var state:states) state.write(0,null);
            long ns=clock.getCurrentThreadCpuTime()-start, bytes=clock.getCurrentThreadAllocatedBytes()-before;
            if(round>=0) {
                elapsed[mode][round]=ns;
                allocated[mode][round]=bytes;
            }
            for(var state:states) {
                assert (state.exile$slots==FULL)==(mode==1);
                assert state.faces()==faces && state.model()==null && StateSlots.frame(state.exile$slots)==null;
            }
            if(round==9) {
                var rows=Collections.newSetFromMap(new IdentityHashMap<StateSlots, Boolean>());
                for(var state:states) rows.add(state.exile$slots);
                counts[mode]=rows.size();
            }
        }
        assert counts[0]==states.length && counts[1]==1;
        for(int i=0;i<2;i++) {
            Arrays.sort(elapsed[i]);
            Arrays.sort(allocated[i]);
            assert allocated[i][4]==(i==0?24L*states.length:0L);
            System.out.printf(Locale.ROOT,"clear %d %s rows=%d medianMs=%.3f alloc=%d%n",
                    states.length,i==0?"distinct-array":"full-block",counts[i],
                    (elapsed[i][4]+elapsed[i][5])/2e6,allocated[i][4]);
        }
        java.lang.ref.Reference.reachabilityFence(model);
    }

    private static void time() {
        sharedRows();
        var stock=new Original[8192];
        var patch=new Trial[stock.length];
        Object model=new Object();
        for(int i=0;i<stock.length;i++) {
            var s=stock[i]=new Original();
            var t=patch[i]=new Trial();
            t.write(2,DEFAULT);
            t.write(0,s.model=new SoftReference<>(model));
            t.write(2,s.faces=new VoxelShape[i%2==0?6:5]);
        }
        var clock=ManagementFactory.getThreadMXBean();
        long[][] values=new long[2][9];
        for(int i=-4;i<9;i++) for(int a=0;a<2;a++) {
            int mode=(a+i)&1;
            long start=clock.getCurrentThreadCpuTime();
            int count=read(stock,patch,mode==1);
            long elapsed=clock.getCurrentThreadCpuTime()-start;
            assert count==524288;
            if(i>=0) values[mode][i]=elapsed;
        }
        for(var v:values) Arrays.sort(v);
        System.out.printf(Locale.ROOT,"paired cache reads 1048576 medianMs=%.3f/%.3f%n",values[0][4]/1e6,values[1][4]/1e6);
        var stat=(com.sun.management.ThreadMXBean)clock;
        for(int i=0;i<4;i++) {
            long before=stat.getCurrentThreadAllocatedBytes(), begin=clock.getCurrentThreadCpuTime();
            for(var s:stock) s.model=null;
            long cleared=clock.getCurrentThreadCpuTime();
            long first=stat.getCurrentThreadAllocatedBytes();
            for(var t:patch) t.write(0,null);
            long finished=clock.getCurrentThreadCpuTime();
            long end=stat.getCurrentThreadAllocatedBytes();
            if(i==3) System.out.printf(Locale.ROOT,"clear 8192 models, keep custom faces: us=%d/%d alloc=%d/%d%n",
                    (cleared-begin)/1000,(finished-cleared)/1000,first-before,end-first);
            for(var s:stock) s.model=new SoftReference<>(model);
            for(var t:patch) t.write(0,new SoftReference<>(model));
        }
        java.lang.ref.Reference.reachabilityFence(model);
    }
}
