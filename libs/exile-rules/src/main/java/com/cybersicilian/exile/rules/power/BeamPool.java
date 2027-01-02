package com.cybersicilian.exile.rules.power;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjLongConsumer;

/** One address. Only the position of the next fractional share survives the tick. */
public final class BeamPool<T> {
    private final Map<T, Long> offers = new LinkedHashMap<>();
    private long total;
    private int cursor;

    public boolean isEmpty() { return total == 0; }

    public boolean offer(T input, long power) {
        if (power <= 0 || power > Long.MAX_VALUE - total) return false;
        offers.merge(input, power, Long::sum);
        total += power;
        return true;
    }

    public void withdraw(T input) {
        Long power = offers.remove(input);
        if (power != null) total -= power;
    }

    /** The caller supplies a stable, duplicate-free list of live outputs. Never carry light into the next tick. */
    public void distribute(List<T> outputs, ObjLongConsumer<T> emit) {
        long power = total;
        total = 0;
        offers.clear();
        int count = outputs.size();
        if (count == 0 || power == 0) return;
        long base = power / count;
        int extra = (int) (power % count);
        int index = cursor % count;
        for (int i = 0; i < count; i++) {
            long share = base + (i < extra ? 1 : 0);
            if (share > 0) emit.accept(outputs.get(index), share);
            if (++index == count) index = 0;
        }
        cursor = (int) (((long) cursor + extra) % count);
    }
}
