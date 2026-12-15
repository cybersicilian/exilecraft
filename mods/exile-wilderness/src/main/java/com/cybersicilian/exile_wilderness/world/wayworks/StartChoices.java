package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Draw in registry order. A rejected location removes only that entry, even
 * when two entries refer to the same structure. No mutable state across chunks. */
final class StartChoices<T> {
    final List<T> entries;
    private final int[] weights;
    private final int total;

    StartChoices(List<T> entries, ToIntFunction<T> weight) {
        this.entries=List.copyOf(entries);
        weights=entries.stream().mapToInt(weight).toArray();
        int sum=0;
        for (int w : weights) sum+=w;
        total=sum;
    }

    boolean select(IntUnaryOperator draw, Predicate<T> start) {
        if (weights.length==1) return start.test(entries.getFirst());
        boolean[] tried=null;
        int remaining=total;
        while (remaining>0) {
            int ticket=draw.applyAsInt(remaining);
            for (int i=0;i<weights.length;i++) {
                if (tried!=null && tried[i]) continue;
                ticket-=weights[i];
                if (ticket>=0) continue;
                if (start.test(entries.get(i))) return true;
                if (tried==null) tried=new boolean[weights.length];
                tried[i]=true;
                remaining-=weights[i];
                break;
            }
        }
        return false;
    }
}
