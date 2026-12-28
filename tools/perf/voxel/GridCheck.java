package net.minecraft.world.phys.shapes;

import com.cybersicilian.exile_core.client.perf.GridJoin;
import it.unimi.dsi.fastutil.doubles.*;
import net.caffeinemc.mods.lithium.common.shapes.pairs.LithiumDoublePairList;
import net.minecraft.core.Direction;
import java.util.*;
import static net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape.*;

public class GridCheck {
    record Pair(IndexMerger axis,int a,int b) {}
    static DoubleList list(double... values) { return DoubleArrayList.wrap(values); }
    static List<Pair> pairs = new ArrayList<>();
    static void init() {
        var u=list(0,.15,.6,.8,1);
        var v=list(-.05,.1,.6,.9,1,1.1);
        var w=list(1.2,1.5,1.8);
        for(boolean a : new boolean[]{false,true}) for(boolean b : new boolean[]{false,true}) {
            pairs.add(new Pair(new LithiumDoublePairList(u,v,a,b),4,5));
            pairs.add(new Pair(new IndirectMerger(u,v,a,b),4,5));
        }
        pairs.add(new Pair(new NonOverlappingMerger(u,w,false),4,2));
        pairs.add(new Pair(new NonOverlappingMerger(u,w,true),2,4));
        pairs.add(new Pair(new IdenticalMerger(u),4,4));
        pairs.add(new Pair(new DiscreteCubeMerger(2,3),2,3));
        pairs.add(new Pair(new IdenticalMerger(list(0)),0,0));
        pairs.add(new Pair(new IdenticalMerger(list(0,1)),1,1));
        for (var p:pairs) assert GridJoin.supported(p.axis) : p;
        var unknown = new IdenticalMerger(u){};
        assert !GridJoin.supported(unknown);
        pairs.add(new Pair(unknown,4,4));
    }
    static BitSetDiscreteVoxelShape make(Random rng,int x,int y,int z) {
        var out = new BitSetDiscreteVoxelShape(x,y,z);
        for(int i=0;i<x;i++) for(int j=0;j<y;j++) for(int k=0;k<z;k++)
            if (rng.nextBoolean()) out.fill(i,j,k);
        return out;
    }
    static final class Trace implements BooleanOp {
        final int mask;
        int n;
        long trace;
        Trace(int mask) {this.mask=mask;}
        public boolean apply(boolean a,boolean b) {
            int bits=(a?1:0) | (b?2:0);
            trace=trace*31+bits;
            n++;
            return ((mask>>bits)&1)!=0;
        }
    }
    static void compare(Pair x,Pair y,Pair z,int mask,Random rng) {
        var a=make(rng,x.a,y.a,z.a);
        var b=make(rng,x.b,y.b,z.b);
        var left=new Trace(mask);
        var right=new Trace(mask);
        var ref=originalJoin(a,b,x.axis,y.axis,z.axis,left);
        var out=join(a,b,x.axis,y.axis,z.axis,right);
        assert left.n==right.n && left.trace==right.trace;
        assert ref.isEmpty()==out.isEmpty();
        for(Direction.Axis d:Direction.Axis.values()) {
            assert ref.getSize(d)==out.getSize(d);
            assert ref.firstFull(d)==out.firstFull(d);
            assert ref.lastFull(d)==out.lastFull(d);
        }
        for(int i=0;i<ref.xSize;i++) for(int j=0;j<ref.ySize;j++) for(int k=0;k<ref.zSize;k++)
            assert ref.isFull(i,j,k)==out.isFull(i,j,k);
    }
    public static void main(String[] args) {
        init();
        var rng = new Random(3709);
        int checks=0;
        for(var x:pairs) for(var y:pairs) for(var z:pairs) for(int m=0;m<16;m++){
            compare(x,y,z,m,rng);
            checks++;
        }
        var s=new IdenticalMerger(list(0,.5,1));
        var shape=make(rng,2,2,2);
        var nested=join(shape,shape,s,s,s,(a,b)->{
            var inside=join(shape,shape,s,s,s,BooleanOp.NOT_SAME);
            assert inside.isEmpty();
            return a!=b;
        });
        assert nested.isEmpty();
        System.out.println("PASS "+checks+" differential joins, all 16 truth tables, bounds, occupancy, operation trace, unknown subclass and recursive join");
    }
}
