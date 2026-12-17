package com.cybersicilian.exile.rules.ask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A varied choice from a list that repeats itself: things are taken in turns, one of each sort before a second of any, so
 * a board of twelve asks is not ten people wanting bread. Order is kept within a sort and between sorts. No Minecraft
 * types.
 */
public final class Spread {
    private Spread() {
    }

    /** At most {@code most} of {@code all}, at most {@code each} of any one {@code sort}, dealt round the sorts in turn. */
    public static <T, K> List<T> of(List<T> all, Function<T, K> sort, int each, int most) {
        Map<K, List<T>> bySort = new LinkedHashMap<>();
        for (T t : all) bySort.computeIfAbsent(sort.apply(t), k -> new ArrayList<>()).add(t);
        List<T> out = new ArrayList<>();
        for (int turn = 0; turn < each; turn++) {
            boolean any = false;
            for (List<T> same : bySort.values()) {
                if (turn >= same.size()) continue;
                if (out.size() >= most) return out;
                out.add(same.get(turn));
                any = true;
            }
            if (!any) break;
        }
        return out;
    }
}
