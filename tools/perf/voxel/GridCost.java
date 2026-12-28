package net.minecraft.world.phys.shapes;

import com.sun.management.ThreadMXBean;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.caffeinemc.mods.lithium.common.shapes.pairs.LithiumDoublePairList;
import static net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape.*;

/** Measure hot operations with both methods warmed, alternating first position. */
final class GridCost {
    private static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static volatile Object sink;
    private static final BooleanOp[] OPS = { BooleanOp.AND, BooleanOp.OR, BooleanOp.NOT_SAME, BooleanOp.ONLY_FIRST };
    record Sample(double ns, double bytes) {}
    static Sample run(boolean shared, IndexMerger axis, DiscreteVoxelShape a, DiscreteVoxelShape b, int n) {
        long start = BEAN.getCurrentThreadCpuTime(), before=BEAN.getCurrentThreadAllocatedBytes();
        for (int i=0; i<n; ++i) {
            var op=OPS[i&3];
            sink = shared ? join(a,b,axis,axis,axis,op) : originalJoin(a,b,axis,axis,axis,op);
        }
        return new Sample((BEAN.getCurrentThreadCpuTime()-start)/(double)n,
                          (BEAN.getCurrentThreadAllocatedBytes()-before)/(double)n);
    }
    static void bench(int side, IndexMerger axis) {
        int n=Math.max(100, 200000 / (side*side*side));
        var random=new Random(3709);
        var a=GridCheck.make(random,side,side,side);
        var b=GridCheck.make(random,side,side,side);
        var stock=new Sample[5];
        var shared=new Sample[5];
        for(int r=0;r<9;r++) {
            int i=r%5;
            if((r&1)==1) shared[i]=run(true,axis,a,b,n);
            stock[i]=run(false,axis,a,b,n);
            if((r&1)==0) shared[i]=run(true,axis,a,b,n);
        }
        Arrays.sort(stock,Comparator.comparingDouble(Sample::ns));
        Arrays.sort(shared,Comparator.comparingDouble(Sample::ns));
        System.out.printf("%-23s %2d^3 %8.0f->%8.0f cpu ns   %6.0f->%6.0f B%n",
            axis.getClass().getSimpleName(),side,stock[2].ns,shared[2].ns,stock[2].bytes,shared[2].bytes);
    }
    public static void main(String[] args) {
        if (!BEAN.isCurrentThreadCpuTimeSupported()) throw new AssertionError();
        GridCheck.init();
        for(int side:new int[]{1,2,4,8,16}) {
            var list=new DoubleArrayList();
            for(int i=0;i<=side;i++) list.add(i/(double)side);
            bench(side,new IdenticalMerger(list));
            bench(side,new LithiumDoublePairList(list,list,true,true));
            bench(side,new DiscreteCubeMerger(side,side));
        }
    }
}
