package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/** Read-only counts. Representatives keep the actual item's components through packing. */
public final class FreightMath {
    private FreightMath() {}

    public record Lot<T>(T sample, int count) {}

    public static <T> List<Lot<T>> totals(List<T> inputs, BiPredicate<T,T> same, ToIntFunction<T> count) {
        var lots = new ArrayList<Lot<T>>();
        for (T item : inputs) {
            int n = count.applyAsInt(item);
            if (n <= 0) continue;
            int i = 0;
            while (i < lots.size() && !same.test(lots.get(i).sample(), item)) i++;
            if (i == lots.size()) lots.add(new Lot<>(item, n));
            else {
                var first = lots.get(i);
                lots.set(i, new Lot<>(first.sample(), Math.addExact(first.count(), n)));
            }
        }
        return List.copyOf(lots);
    }

    /** Return a complete plan or none, never a prefix that discards overflow. */
    public static <T> List<Lot<T>> pack(List<Lot<T>> lots, ToIntFunction<T> limit, int slots) {
        var result = new ArrayList<Lot<T>>();
        for (var lot : lots) {
            int max = limit.applyAsInt(lot.sample());
            if (max <= 0 || lot.count() <= 0) return List.of();
            for (int left = lot.count(); left > 0; left -= max) {
                if (result.size() >= slots) return List.of();
                result.add(new Lot<>(lot.sample(), Math.min(max, left)));
            }
        }
        return List.copyOf(result);
    }

    public static int request(int target, int stocked, int room, int available) {
        if (stocked < 0 || target <= stocked || available <= 0 || room <= 0) return 0;
        return Math.min(target - stocked, Math.min(available, room));
    }
}
