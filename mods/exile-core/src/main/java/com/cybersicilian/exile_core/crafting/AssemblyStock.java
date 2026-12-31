package com.cybersicilian.exile_core.crafting;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/** Resolve one unit per occupied cell without changing stock. A broad tag can yield to a narrower one. */
public final class AssemblyStock {
    private AssemblyStock() {}

    /** Return the stock index for each required part, or no indices when a complete batch cannot be filled. */
    public static <P, S> int[] assign(List<P> parts, List<S> stock, ToIntFunction<S> count,
                                     BiPredicate<P, S> accepts) {
        int[] remaining = stock.stream().mapToInt(count).toArray();
        int[] slots = new int[parts.size()];
        Arrays.fill(slots, -1);
        for (int i = 0; i < slots.length; i++) {
            if (!place(i, parts, stock, accepts, remaining, slots, new boolean[stock.size()])) return new int[0];
        }
        return slots;
    }

    private static <P, S> boolean place(int cell, List<P> parts, List<S> stock, BiPredicate<P, S> accepts,
                                        int[] remaining, int[] slots, boolean[] tried) {
        for (int s = 0; s < stock.size(); s++) {
            if (tried[s] || !accepts.test(parts.get(cell), stock.get(s))) continue;
            tried[s] = true;
            if (remaining[s] > 0) {
                remaining[s]--;
                slots[cell] = s;
                return true;
            }
            for (int other = 0; other < slots.length; other++) {
                if (slots[other] == s && place(other, parts, stock, accepts, remaining, slots, tried)) {
                    slots[cell] = s;
                    return true;
                }
            }
        }
        return false;
    }
}
