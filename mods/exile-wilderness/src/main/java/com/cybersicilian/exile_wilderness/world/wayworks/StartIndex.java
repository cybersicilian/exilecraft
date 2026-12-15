package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** A bounded spatial index for ordered, seeded placement rules. Only the
 * candidate, never acceptance, is cached. A rule without a predictable
 * candidate is always passed through at its original position. */
final class StartIndex<T> {
    interface Rule {
        int spacing();
        long candidate(int x, int z);
    }

    static long key(int x, int z) {
        return ((long)x<<32) | (z&0xffffffffL);
    }

    private static final int SIDE=16;
    private record Cell<T>(long key, List<List<T>> rows) {}
    private final AtomicReferenceArray<Cell<T>> cells = new AtomicReferenceArray<>(128);
    private final List<T> all;
    private final Rule[] rules;
    private final BitSet always = new BitSet();
    private final List<T> delegates;

    StartIndex(List<T> all, java.util.function.Function<T,Rule> planner) {
        this.all = List.copyOf(all);
        rules = new Rule[all.size()];
        for (int i=0;i<rules.length;i++) {
            rules[i]=planner.apply(all.get(i));
            if (rules[i]==null || rules[i].spacing()<=1) always.set(i);
        }
        delegates=ordered(always);
    }

    List<T> at(int x, int z) {
        int left=x & -SIDE, top=z & -SIDE;
        long key=key(left,top);
        int slot=((left>>4)*31 + (top>>4)) & (cells.length()-1);
        Cell<T> cell=cells.get(slot);
        if (cell==null || cell.key!=key) {
            cell=plan(key,left,top);
            cells.set(slot,cell);
        }
        return cell.rows.get((z-top)*SIDE+x-left);
    }

    private Cell<T> plan(long key, int left, int top) {
        BitSet[] rows = new BitSet[SIDE*SIDE];
        for (int i=always.nextClearBit(0);i<rules.length;i=always.nextClearBit(i+1)) {
            Rule rule=rules[i];
            int step=rule.spacing();
            int x0=Math.floorDiv(left,step)*step, z0=Math.floorDiv(top,step)*step;
            for (int x=x0;x<left+SIDE;x+=step) for (int z=z0;z<top+SIDE;z+=step) {
                long p=rule.candidate(x,z);
                int dx=(int)(p>>32)-left, dz=(int)p-top;
                if (dx<0 || dz<0 || dx>=SIDE || dz>=SIDE) continue;
                int j=dz*SIDE+dx;
                if (rows[j]==null) rows[j]=(BitSet)always.clone();
                rows[j].set(i);
            }
        }
        List<List<T>> result = new ArrayList<>(rows.length);
        for (BitSet row : rows) result.add(row==null ? delegates : ordered(row));
        return new Cell<>(key,result);
    }

    private List<T> ordered(BitSet mask) {
        List<T> result=new ArrayList<>(mask.cardinality());
        for (int i=mask.nextSetBit(0);i>=0;i=mask.nextSetBit(i+1)) result.add(all.get(i));
        return List.copyOf(result);
    }
}
