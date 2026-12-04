package com.cybersicilian.exile.rules.accessory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Matching a combination's needs to what was laid out (design: Accessories, Combining). A combination names the
 * accessories it joins and the cost it takes; every need takes exactly one input, and every input meets exactly one
 * need, in any order, as a shapeless recipe does. Needs are tried in order, so the first part's input is the host the
 * others join.
 *
 * <p>Plain matching with backtracking: the grid holds at most nine inputs, so the search is tiny.
 */
public final class ComboMatch {
    private ComboMatch() {}

    /**
     * Which input meets each need, or null when they don't pair up one to one.
     *
     * @param needs  what the combination asks for, parts first, then cost
     * @param inputs the non-empty inputs laid out
     * @param meets  whether an input meets a need
     * @return for need i, the index of its input in {@code inputs}
     */
    public static <N, I> int[] assign(List<N> needs, List<I> inputs, BiPredicate<N, I> meets) {
        if (needs.size() != inputs.size()) return null;
        int[] chosen = new int[needs.size()];
        Arrays.fill(chosen, -1);
        boolean[] used = new boolean[inputs.size()];
        return place(0, needs, inputs, meets, chosen, used) ? chosen : null;
    }

    private static <N, I> boolean place(int need, List<N> needs, List<I> inputs, BiPredicate<N, I> meets,
                                        int[] chosen, boolean[] used) {
        if (need == needs.size()) return true;
        for (int i = 0; i < inputs.size(); i++) {
            if (used[i] || !meets.test(needs.get(need), inputs.get(i))) continue;
            used[i] = true;
            chosen[need] = i;
            if (place(need + 1, needs, inputs, meets, chosen, used)) return true;
            used[i] = false;
        }
        chosen[need] = -1;
        return false;
    }

    /**
     * The parts a combined accessory holds after a combination: every part of every joined accessory, flattened, so a
     * combination of combinations holds the plain accessories it was made from, the host's own first.
     *
     * @param joined for each joined accessory after the host, the accessory itself stripped of its parts, then its parts
     */
    public static <T> List<T> flatten(List<T> hostParts, List<List<T>> joined) {
        List<T> out = new ArrayList<>(hostParts);
        joined.forEach(out::addAll);
        return out;
    }
}
