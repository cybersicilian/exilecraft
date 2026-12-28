import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;
import net.minecraft.world.level.block.state.properties.*;
import malte0811.ferritecore.fastmap.FastMap;

public final class CheckKeys {
    static final ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();
    static final List<FastMap<Integer>> retained=new ArrayList<>();
    static final Map<String,Property<?>> pool=new HashMap<>();
    static final List<String> layouts=new ArrayList<>();
    static long checks,bytes,ns;
    static Property<?> property(String key){
        var bits=key.split(":");
        int n=Integer.parseInt(bits[1]);
        return n==2 ? BooleanProperty.create(bits[0]) : IntegerProperty.create(bits[0],0,n-1);
    }
    static Map<Map<Property<?>,Comparable<?>>,Integer> matrix(List<Property<?>> props,int base){
        var table=new LinkedHashMap<Map<Property<?>,Comparable<?>>,Integer>();
        int size=1;
        List<List<? extends Comparable<?>>> values=new ArrayList<>();
        for(var p:props){
            size*=p.getPossibleValues().size();
            values.add(List.copyOf(p.getPossibleValues()));
        }
        for (int r=0;r<size;r++){
            var row=new IdentityHashMap<Property<?>,Comparable<?>>(props.size());
            int n=r;
            for (int i=0;i<props.size();i++){
                var vals=values.get(i);
                row.put(props.get(i),vals.get(n%vals.size()));
                n/=vals.size();
            }
            table.put(row,base+r);
        }
        return table;
    }
    static void verify(FastMap<Integer> out,List<Property<?>> props,
            Map<Map<Property<?>,Comparable<?>>,Integer> matrix, boolean compact){
        assert out.numProperties()==props.size();
        assert new ArrayList<>(out.getPropertySet()).equals(props);
        for(var e:matrix.entrySet()){
            var row=e.getKey();
            int id=out.getIndexOf(row);
            int expected=0, step=1;
            for(var prop:props){
                int width=prop.getPossibleValues().size();
                int digit=List.copyOf(prop.getPossibleValues()).indexOf(row.get(prop));
                expected+=step*digit;
                step*=compact?width:Integer.highestOneBit(width-1)*2;
            }
            assert id==expected : props+" compact="+compact+" id="+id+" expected="+expected;
            for(var p:props){
                var value=row.get(p);
                assert Objects.equals(out.getValue(id,p),value);
                assert Objects.equals(out.with(id,p,value),e.getValue());
                checks++;
            }
        }
    }
    static void guards(boolean share) throws Exception {
        var a=property("a:3");
        var b=property("b:4");
        var c=property("a:3");
        assert a!=c && a.equals(c);
        List<Property<?>> props=List.of(a,b);
        var first=new FastMap<>(props,matrix(props,0),true);
        var same=new FastMap<>(props,matrix(props,100000),true);
        assert (first.getKey(0)==same.getKey(0))==share;
        assert first.getPropertySet()!=same.getPropertySet();
        assert first.getValue(0,c)==null && first.with(0,c,0)==null;
        assert first.with(0,a,0)==0 && same.with(0,a,0)==100000;
        first.getPropertySet().remove(a);
        assert same.getPropertySet().contains(a);
        for(boolean compact:new boolean[]{true,false}) {
            for(var order:List.of(props,List.<Property<?>>of(b,a),List.<Property<?>>of(c,b))){
                var m=matrix(order,0);
                var fm=new FastMap<>(order,m,compact);
                verify(fm,order,m,compact);
                if (!compact || order!=props) assert fm.getKey(0)!=first.getKey(0);
            }
        }
        var rnd=new Random(3709);
        for(int i=0;i<3000;i++){
            var p=property("other"+i+":3");
            List<Property<?>> keys=List.of(p,b);
            var t=matrix(keys,0);
            boolean compact=rnd.nextBoolean();
            var fm=new FastMap<>(keys,t,compact);
            assert fm.getValue(0,a)==null;
            verify(fm,keys,t,compact);
        }
        System.out.println("PASS identity, mode, order, per-block state ownership, mutable sets and collisions");
    }
    static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
    }
    public static void main(String[] args) throws Exception {
        if(args[1].equals("guards")){guards(args[0].equals("shared"));return;}
        var specs=Files.readAllLines(Path.of("shapes.tsv"));
        boolean shareProperties=args[1].equals("same");
        for(var line:specs){
            var parts=line.split("\\t");
            layouts.addAll(Collections.nCopies(Integer.parseInt(parts[0]),parts[1]));
            for(var key:parts[1].split(" ")) pool.computeIfAbsent(key,CheckKeys::property);
        }
        Collections.shuffle(layouts,new Random(3709));
        var warm=List.<Property<?>>of(property("p:2"),property("q:4"));
        var t=matrix(warm,0);
        for(int i=0;i<100;i++) verify(new FastMap<>(warm,t,true),warm,t,true);
        long start=used(),cells=0;
        for(var spec:layouts){
            var props=new ArrayList<Property<?>>();
            for(var key:spec.split(" ")) props.add(shareProperties?pool.get(key):property(key));
            var table=matrix(props,0);
            long before=bean.getCurrentThreadAllocatedBytes(),cpu=bean.getCurrentThreadCpuTime();
            var fm=new FastMap<>(props,table,true);
            ns+=bean.getCurrentThreadCpuTime()-cpu;
            bytes+=bean.getCurrentThreadAllocatedBytes()-before;
            retained.add(fm);
            verify(fm,props,table,true);
            cells+=table.size();
        }
        long live=used()-start;
        var seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for (var fm:retained)seen.add(fm.getKey(0));
        System.out.printf("%s %s layouts=%d cells=%d checks=%d firstKeys=%d retained=%.3f MiB made=%.3f MiB cpu=%.3f ms%n",
            args[0],args[1],retained.size(),cells,checks,seen.size(),live/1048576.,bytes/1048576.,ns/1e6);
    }
}
