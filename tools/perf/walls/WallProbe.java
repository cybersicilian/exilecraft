import java.io.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import com.google.common.collect.ImmutableMap;
import com.sun.management.ThreadMXBean;
import net.minecraft.world.phys.shapes.*;
import java.util.concurrent.*;

class WallProbe {
    static volatile Object retained;
    static final ThreadMXBean stats=ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    static long allocated() { return stats.getCurrentThreadAllocatedBytes(); }
    static long live() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }
    static Map<State,VoxelShape> make(Fixture w,int index) {
        return index==0?w.makeShapes(4,3,16,0,14,16):w.makeShapes(4,3,24,0,24,24);
    }
    static void record(Fixture w,Map<State,VoxelShape> map,DataOutputStream out) throws Exception {
        assert map.size()==324;
        int present=0;
        for(State s:w.stateDefinition.states){
            boolean expected=(s.id/324==w.offset/324);
            assert map.containsKey(s)==expected;
            if(expected){
                present++;
                assert map.get(s)==map.get(w.stateDefinition.states.get(s.id^1));
            } else assert map.get(s)==null;
        }
        assert present==324;
        for(var entry:map.entrySet()){
            State s=entry.getKey();
            assert s.def==w.stateDefinition;
            out.writeInt(s.id);
            var shape=entry.getValue();
            out.writeUTF(shape.getClass().getName());
            var boxes=shape.toAabbs();
            out.writeInt(boxes.size());
            for(var b:boxes) for(double v:new double[]{b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ})
                out.writeLong(Double.doubleToRawLongBits(v));
        }
        try{map.clear();throw new AssertionError();}catch(UnsupportedOperationException expected){}
    }
    static void rejectBadSeed() throws Exception {
        var c=Class.forName("Cache");
        var capture=c.getMethod("capture",Fixture.class,int.class,Map.class);
        var lookup=c.getMethod("lookup",Fixture.class,int.class);
        var w=new Fixture(1);
        var b=ImmutableMap.<State,VoxelShape>builder();
        for(int i=323;i>=0;i--) b.put(w.stateDefinition.states.get(i),Shapes.empty());
        capture.invoke(null,w,1,b.build());
        assert lookup.invoke(null,w,1)==null;
        assert lookup.invoke(null,w,2)==null;
    }
    static void check(boolean active,String file) throws Exception {
        rejectBadSeed();
        try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            for(int m:new int[]{1,1,0,0,2,3,1}) {
                var w=new Fixture(m);
                for(int k=0;k<2;k++) {
                    int n=Base.calls;
                    var result=make(w,k);
                    boolean fast=active && m<=1 && n>=18;
                    assert Base.calls-n==(fast?0:9):List.of(n,Base.calls,k,m);
                    record(w,result,out);
                }
            }
            var odd=new Fixture(1);
            int start=Base.calls;
            record(odd,odd.makeShapes(4,3,16,-0f,14,16),out);
            record(odd,odd.makeShapes(4,3,16,0,12,16),out);
            assert Base.calls-start==18;
        }
        if(active){
            try(var pool=Executors.newFixedThreadPool(2)){
                var futures=new ArrayList<Future<Map<State,VoxelShape>>>();
                for(int i=0;i<16;i++)futures.add(pool.submit(()->make(new Fixture(1),0)));
                var walls=Collections.newSetFromMap(new IdentityHashMap<State,Boolean>());
                var first=futures.getFirst().get().values().iterator().next();
                for(var f:futures){
                    var map=f.get();
                    assert map.size()==324 && first==map.values().iterator().next();
                    for(var s:map.keySet())assert walls.add(s);
                }
            }
        }
        System.out.println("PASS ordered outline/collision map export, variants, mismatched geometry, ownership, cache="+active);
    }
    // Confirm a normal six-property ModernFix hit still takes precedence. Clear only
    // the isolated fixture caches, then remove our tables again before the second query.
    static void clearTables() throws Exception {
        for(String name:List.of("outline","collision")) {
            var field=Class.forName("Cache").getDeclaredField(name);
            field.setAccessible(true);
            field.set(null,null);
        }
    }
    static void existingHits() throws Exception {
        Fixture.CACHE_BY_SHAPE_VALS.clear();
        clearTables();
        var a=new Fixture(0);
        var b=new Fixture(0);
        int start=Base.calls;
        for(int k=0;k<2;k++) {
            var first=make(a,k);
            clearTables();
            var second=make(b,k);
            for(int i=0;i<324;i++)
                assert first.get(a.stateDefinition.states.get(i))==second.get(b.stateDefinition.states.get(i));
        }
        assert Base.calls-start==18;
        System.out.println("PASS ModernFix retained both ordinary wall hits");
    }
    public static void main(String[] args) throws Exception {
        boolean active=args[0].equals("on");
        check(active,args[0]+".boxes");
        var blocks=new Fixture[Integer.parseInt(args[1])];
        for(int i=0;i<blocks.length;i++) blocks[i]=new Fixture(i%4==0?1:0);
        var all=new ArrayList<Map<State,VoxelShape>>(2*blocks.length);
        retained=all;
        int start=Base.calls;
        long used=live(), bytes=allocated(), cpu=stats.getCurrentThreadCpuTime();
        for(var w:blocks)for(int k=0;k<2;k++)all.add(make(w,k));
        cpu=stats.getCurrentThreadCpuTime()-cpu;
        bytes=allocated()-bytes;
        long increase=live()-used;
        var refs=Collections.newSetFromMap(new IdentityHashMap<VoxelShape,Boolean>());
        for(var map:all)refs.addAll(map.values());
        System.out.printf(Locale.ROOT,"%s walls=%d maps=%d distinctShapes=%d calls=%d retained=%.3f MiB allocated=%.3f MiB CPU=%.2f ms%n",
                args[0],blocks.length,all.size(),refs.size(),Base.calls-start,increase/1048576.,bytes/1048576.,cpu/1e6);
        assert Base.calls-start==(active?0:18*blocks.length);
        java.lang.ref.Reference.reachabilityFence(blocks);
        existingHits();
    }
}
