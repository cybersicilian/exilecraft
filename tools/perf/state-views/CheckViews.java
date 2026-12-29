import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import java.util.concurrent.*;
import java.lang.reflect.Field;
import malte0811.ferritecore.impl.FastMapEntryMap;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.*;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import malte0811.ferritecore.ducks.FastMapStateHolder;

public class CheckViews extends StateHolder<String,CheckViews> {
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
        assert single.getValues()==single.getValues() && location(single).variant().isEmpty();
        var custom=new Reference2ObjectArrayMap<Property<?>,Comparable<?>>();
        custom.put(A,7);
        ((FastMapStateHolder<CheckViews>)(Object)rows[0]).replacePropertyMap(custom);
        assert rows[0].getValues()==custom && rows[0].getValue(A)==7 && !rows[0].hasProperty(C);
        assert location(rows[0]).variant().equals("a=7");
        var table=new LinkedHashMap<Map<Property<?>,Comparable<?>>,CheckViews>();
        for (boolean value:new boolean[]{true,false}) {
            var properties=new Reference2ObjectArrayMap<Property<?>,Comparable<?>>();
            properties.put(C,value);
            table.put(properties,new CheckViews(properties) {});
        }
        for (var sub:table.values()) sub.populateNeighbours(table);
        var sub=table.values().iterator().next();
        var field=StateHolder.class.getDeclaredField("values");
        field.setAccessible(true);
        assert location(sub).variant().equals("c=true") && field.get(sub)!=null;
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
        var rows=build();
        for (var row:rows) assert f.get(row) instanceof FastMapEntryMap && row.getValues()==f.get(row);
        assert location(rows[0]).variant().equals("a=0,b=0,c=false");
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

    private static CheckViews[] mixedStates;

    // 1 to 8 properties, repeated layouts and the same identity on different grids.
    // Reads include an equal-looking miss and membership on the widest definitions.
    public static long mixed(int percent) {
        if (mixedStates==null) {
            var states=new ArrayList<CheckViews>();
            var flags=new BooleanProperty[7];
            for(int j=0;j<flags.length;j++) flags[j]=BooleanProperty.create("flag"+j);
            for(int copies=0;copies<2;copies++) for(int width=0;width<8;width++) {
                var rows=new LinkedHashMap<Map<Property<?>,Comparable<?>>,CheckViews>();
                for(int i=0;i<(64<<width);i++) {
                    var row=new Reference2ObjectArrayMap<Property<?>,Comparable<?>>(width+1);
                    row.put(A,i&63);
                    for(int j=0;j<width;j++) row.put(flags[j],(i&(64<<j))!=0);
                    rows.put(row,new CheckViews(row));
                }
                for(var state:rows.values()) state.populateNeighbours(rows);
                states.addAll(rows.values());
            }
            Collections.shuffle(states,new Random(3709));
            mixedStates=states.toArray(CheckViews[]::new);
        }
        for(int i=0;i<mixedStates.length*percent/100;i++) assert mixedStates[i].getValues()!=null;
        var clock=ManagementFactory.getThreadMXBean();
        long start=clock.getCurrentThreadCpuTime();
        int total=0;
        for(int i=0;i<8;i++) for(var state:mixedStates)
            total+=state.getValue(A)+(state.hasProperty(A)?1:0)+(state.hasProperty(OTHER)?100:0);
        long duration=clock.getCurrentThreadCpuTime()-start;
        assert total==8*255*2*32*65 : total;
        return duration;
    }

    private static final ResourceLocation ID=ResourceLocation.parse("fixture:lamp");

    private static ModelResourceLocation location(CheckViews state) {
        return BlockModelShaper.stateToModelLocation(ID,(BlockState)(Object) state);
    }

    private static void names(Field field, String mode) throws Exception {
        boolean deferred=mode.equals("patch");
        var states=build();
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        location(states[0]);
        var keys=new ModelResourceLocation[states.length];
        long start=bean.getCurrentThreadAllocatedBytes();
        for(int i=0;i<states.length;i++) keys[i]=location(states[i]);
        long allocated=bean.getCurrentThreadAllocatedBytes()-start;
        int opened=0;
        for(int i=0;i<states.length;i++) {
            assert keys[i].id()==ID;
            assert keys[i].variant().equals("a="+(i&63)+",b="+((i>>6)&31)+",c="+(i>=2048));
            if(field.get(states[i])!=null) opened++;
        }
        assert opened==(deferred?0:states.length);
        for(int i=0;i<states.length;i++) {
            var view=states[i].getValues();
            assert keys[i].variant().equals(BlockModelShaper.statePropertiesToString(view));
            assert keys[i].equals(location(states[i])) && states[i].getValues()==view;
        }
        System.out.println("PASS "+mode+" 4096 model keys, opened="+opened+" allocated="+allocated);
        mixed(0);
        long before=bean.getCurrentThreadAllocatedBytes();
        var variants=new ModelResourceLocation[mixedStates.length];
        for(int i=0;i<mixedStates.length;i++) variants[i]=location(mixedStates[i]);
        long bytes=bean.getCurrentThreadAllocatedBytes()-before;
        int count=0;
        for(int i=0;i<mixedStates.length;i++) {
            var state=mixedStates[i];
            if(field.get(state)!=null) count++;
            assert variants[i].variant().equals(BlockModelShaper.statePropertiesToString(state.getValues()));
        }
        assert count==(deferred?0:variants.length);
        // FastMap exposes a mutable property set. Its current iteration order, even
        // after a removal, must still match the map that FerriteCore would supply.
        var changed=build()[7];
        try { changed.getProperties().remove(A); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) {}
        assert ((FastMapStateHolder<?>)(Object)changed).getStateMap().getPropertySet().remove(A);
        var changedName=location(changed);
        assert (field.get(changed)==null)==deferred;
        assert changedName.variant().equals("b=0,c=false");
        assert changedName.variant().equals(BlockModelShaper.statePropertiesToString(changed.getValues()));
        System.out.println("PASS "+mode+" "+variants.length+" mixed model keys, opened="+count+" allocated="+bytes);
    }

    public static long names(int percent) {
        if (sample==null) sample=build();
        for(int i=0;i<sample.length*percent/100;i++) assert sample[i].getValues()!=null;
        var clock=ManagementFactory.getThreadMXBean();
        long start=clock.getCurrentThreadCpuTime();
        int total=0;
        for(int k=0;k<8;k++) for(var s:sample) total+=location(s).variant().length();
        long duration=clock.getCurrentThreadCpuTime()-start;
        assert total>0;
        return duration;
    }

    public static void main(String[] args) throws Exception {
        boolean patch=!args[0].equals("stock");
        var field=StateHolder.class.getDeclaredField("values");
        field.setAccessible(true);
        names(field,args[0]);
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
