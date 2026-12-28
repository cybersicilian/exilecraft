import com.cybersicilian.exile_core.client.perf.StatePermutation;
import com.google.common.collect.ImmutableList;
import java.util.*;
import malte0811.ferritecore.fastmap.FastMap;
import net.minecraft.world.level.block.state.properties.Property;

public class MatrixProbe {
    public static void run() throws Exception {
        for(int n:new int[]{4,16,96}) {
            List<Property<?>> props=List.of(CheckKeys.property("a:"+n),CheckKeys.property("b:4"),CheckKeys.property("c:4"));
            var matrix=CheckKeys.matrix(props,1000);
            var table=new FastMap<>(props,matrix,true);
            var list=new ArrayList<>(matrix.values());
            Collections.reverse(list);
            ((StatePermutation.Matrix)(Object)table).exile$packStates(ImmutableList.copyOf(list));
            var field=FastMap.class.getDeclaredField("valueMatrix");
            field.setAccessible(true);
            assert field.get(table) instanceof StatePermutation;
            CheckKeys.verify(table,props,matrix,true);
            for(var row:matrix.entrySet()) {
                int id=table.getIndexOf(row.getKey());
                for(var prop:props) for(var next:prop.getPossibleValues()) {
                    var changed=new IdentityHashMap<>(row.getKey());
                    changed.put(prop,next);
                    var expected=matrix.get(changed);
                    assert expected!=null && table.with(id,prop,next)==expected;
                }
            }
            System.out.println("PASS real FastMap "+matrix.size()+" states all transitions by identity");
        }
    }
}
