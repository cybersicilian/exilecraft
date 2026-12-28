import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import java.lang.reflect.Field;
import malte0811.ferritecore.impl.FastMapEntryMap;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.*;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import malte0811.ferritecore.ducks.FastMapStateHolder;

public final class CheckViews extends StateHolder<String,CheckViews> {
    private static final IntegerProperty A = IntegerProperty.create("a",0,63);
    private static final IntegerProperty B = IntegerProperty.create("b",0,31);
    private static final BooleanProperty C = BooleanProperty.create("c");
    private static final IntegerProperty OTHER = IntegerProperty.create("a",0,63);
    private static final List<Property<?>> KEYS = List.of(A,B,C);
    CheckViews(Reference2ObjectArrayMap<Property<?>,Comparable<?>> values) {
        super("test",values,null);
    }
    private static CheckViews[] build() {
        var rows=new LinkedHashMap<Map<Property<?>,Comparable<?>>,CheckViews>();
        for(int i=0;i<4096;i++) {
            var row = new Reference2ObjectArrayMap<Property<?>,Comparable<?>>(3);
            row.put(A,i&63);
            row.put(B,(i>>6)&31);
            row.put(C,i>=2048);
            var state=new CheckViews(row);
            assert state.getValues()==row && state.getValue(A)==(i&63);
            rows.put(row,state);
        }
        for(var state:rows.values()) state.populateNeighbours(rows);
        return rows.values().toArray(CheckViews[]::new);
    }

    @SuppressWarnings("unchecked")
    static void concurrency() throws Exception {
        var rows=build();
        var gate=new CyclicBarrier(4);
        var pool=Executors.newFixedThreadPool(4);
        try {
            List<Future<Object[]>> results=new ArrayList<>();
            for(int t=0;t<4;t++) {
                boolean normal=t%2==0;
                results.add(pool.submit(()->{
                    Object[] seen=new Object[rows.length];
                    gate.await(10,TimeUnit.SECONDS);
                    for(int i=0;i<rows.length;i++) {
                        var s=rows[i];
                        seen[i]=normal?s.getValues():((FastMapStateHolder<?>)(Object)s).getVanillaPropertyMap();
                        assert s.getValue(B)==((i>>6)&31);
                    }
                    return seen;
                }));
            }
            for(var result:results) {
                var views=result.get(15,TimeUnit.SECONDS);
                for(int i=0;i<rows.length;i++) {
                    assert rows[i].getValues()==views[i] && views[i].getClass()==FastMapEntryMap.class;
                    if(i>0) assert views[i]!=views[i-1];
                }
            }
        } finally { pool.shutdownNow(); }

        var empty=new Reference2ObjectArrayMap<Property<?>,Comparable<?>>();
        var single=new CheckViews(empty);
        single.populateNeighbours(Map.of(empty,single));
        assert single.getValues().isEmpty() && !single.hasProperty(A);
        assert single.getValues()==single.getValues();
        var custom=new Reference2ObjectArrayMap<Property<?>,Comparable<?>>();
        custom.put(A,7);
        ((FastMapStateHolder<CheckViews>)(Object)rows[0]).replacePropertyMap(custom);
        assert rows[0].getValues()==custom && rows[0].getValue(A)==7 && !rows[0].hasProperty(C);
        assert rows[1].getValue(A)==1;
        System.out.println("PASS concurrent first access, empty state and explicit replacement");
    }

    static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
    }

    static void retained(Field field, boolean patch) throws Exception {
        // Warm the paths before measuring a larger cohort. Keep every state reachable.
        Object wrapper=build()[0].getValues();
        long unit=Sizes.size(wrapper);
        var all=new CheckViews[64][];
        var timer=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        long base=used();
        long allocation=timer.getCurrentThreadAllocatedBytes();
        for(int i=0;i<all.length;i++) all[i]=build();
        long built=timer.getCurrentThreadAllocatedBytes()-allocation;
        System.out.printf(Locale.ROOT,"construction allocation %.3f MiB%n",built/1048576.0);
        for(int percent:new int[]{0,25,100}) {
            int count=0;
            for(var rows:all) {
                for(int i=0;i<rows.length;i++) {
                    if(i<rows.length*percent/100) assert rows[i].getValues().get(A).equals(i&63);
                    if(field.get(rows[i])!=null) count++;
                }
            }
            long delta=used()-base;
            int total=all.length*all[0].length;
            assert count==(patch?total*percent/100:total);
            System.out.printf(Locale.ROOT,"opened=%d%% states=%d views=%d each=%d wrapperBytes=%d retainedMiB=%.3f%n",
                    percent,total,count,unit,unit*count,delta/1048576.0);
        }
        java.lang.ref.Reference.reachabilityFence(all);
    }

    public static void eager() throws Exception {
        var f=StateHolder.class.getDeclaredField("values");
        f.setAccessible(true);
        for (var row:build()) assert f.get(row) instanceof FastMapEntryMap && row.getValues()==f.get(row);
    }

    private static CheckViews[] sample;
    public static long reads(int percent) {
        if (sample==null) sample=build();
        for (int i=0;i<sample.length*percent/100;i++) assert sample[i].getValues()!=null;
        var clock=ManagementFactory.getThreadMXBean();
        long start=clock.getCurrentThreadCpuTime();
        int total=0;
        for(int k=0;k<256;k++)for(var s:sample)total+=s.getValue(A)+s.getValue(B)+(s.hasProperty(C)?1:0);
        long duration=clock.getCurrentThreadCpuTime()-start;
        assert total==50331648;
        return duration;
    }

    public static void main(String[] args) throws Exception {
        boolean patch=args[0].equals("patch");
        var field=StateHolder.class.getDeclaredField("values");
        field.setAccessible(true);
        var states=build();
        for(int i=0;i<states.length;i++) {
            var state=states[i];
            assert (field.get(state)==null)==patch;
            assert state.getValue(A)==(i&63) && state.getValue(B)==((i>>6)&31) && state.getValue(C)==(i>=2048);
            assert !state.hasProperty(OTHER) && state.getOptionalValue(OTHER).isEmpty() && state.trySetValue(OTHER,1)==state;
            assert state.hasProperty(A) && state.getOptionalValue(A).orElseThrow()==(i&63);
            assert new ArrayList<>(state.getProperties()).equals(KEYS);
            for(var v:A.getPossibleValues()) assert state.setValue(A,v)==states[(i&~63)|v];
            for(var v:B.getPossibleValues()) assert state.trySetValue(B,v)==states[(i&~(31<<6))|(v<<6)];
            assert state.cycle(C)==states[i^2048];
            assert (field.get(state)==null)==patch;
        }
        System.out.println("PASS "+args[0]+" point reads and transitions over "+states.length+" states");
        try { states[0].getValue(OTHER); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        try { states[0].setValue(A,65); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        for (int i=0;i<states.length;i++) {
            var s=states[i];
            Object view=s.getValues();
            assert s.getValues().get(A).equals(i&63);
            assert new ArrayList<>(s.getValues().keySet()).equals(KEYS);
            assert s.getValues().size()==3 && s.getValues().entrySet().size()==3;
            assert s.setValue(B,0)==states[i&~(31<<6)];
            assert view==s.getValues() && view==((FastMapStateHolder<?>)(Object)s).getVanillaPropertyMap();
        }
        concurrency();
        retained(field,patch);
    }
}
