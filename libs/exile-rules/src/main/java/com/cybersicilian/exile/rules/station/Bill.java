package com.cybersicilian.exile.rules.station;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * A recipe read as a bill of materials rather than a shape (docs/crafting-stations.md): the stations past the stump
 * hold their makings on a parts tray, a stack per place, and a recipe matches when every one of its ingredient units
 * can be served from a place whose item it takes, no place giving more than it holds, and every place that holds
 * anything giving at least one (nothing stray on the tray). The pattern a shaped recipe draws no longer matters; how
 * many kinds it takes, and so how many places, does.
 *
 * <p>Solved as a flow with lower bounds (each unit served exactly once, each laid place used at least once), so it is
 * exact however the ingredients overlap. Pure and generic: units and places are indices.
 */
public final class Bill {
    private Bill() {}

    /**
     * Which place serves each unit, or null when the tray can't make one set.
     *
     * @param units  how many ingredient units one set takes
     * @param counts how many items each place holds (0 for a bare place)
     * @param fits   whether place {@code p}'s item serves unit {@code u}: {@code fits.test(u, p)}
     */
    public static int[] assign(int units, int[] counts, BiPredicate<Integer, Integer> fits) {
        return assign(units, counts, fits, true);
    }

    /** Draw from inventory. Unlike a station tray, unrelated and surplus stacks may stay untouched.
     * A null result never authorizes a partial withdrawal. */
    public static int[] pick(int units, int[] counts, BiPredicate<Integer, Integer> fits) {
        return units == 0 ? new int[0] : assign(units, counts, fits, false);
    }

    private static int[] assign(int units, int[] counts, BiPredicate<Integer, Integer> fits, boolean tray) {
        int places = counts.length;
        int laid = 0;
        for (int c : counts) if (c > 0) laid++;
        if (units <= 0 || (tray && laid > units)) return null;   // a stray place can't be used by fewer units than places
        // nodes: s, units, places, t, then the lower-bound source and sink
        int s = 0, u0 = 1, p0 = 1 + units, t = p0 + places, ss = t + 1, tt = t + 2;
        Flow f = new Flow(tt + 1);
        int[] unitEdge = new int[units * places];
        Arrays.fill(unitEdge, -1);
        int lows = 0;
        for (int u = 0; u < units; u++) {
            // s -> unit, exactly 1: a demand of one at the unit, one more at s
            f.add(ss, u0 + u, 1);
            lows++;
            for (int p = 0; p < places; p++) {
                if (counts[p] > 0 && fits.test(u, p)) unitEdge[u * places + p] = f.add(u0 + u, p0 + p, 1);
            }
        }
        f.add(s, tt, units);
        for (int p = 0; p < places; p++) {
            if (counts[p] <= 0) continue;
            f.add(p0 + p, t, counts[p] - (tray ? 1 : 0));
            if (!tray) continue;
            f.add(ss, t, 1);
            f.add(p0 + p, tt, 1);
            lows++;
        }
        f.add(t, s, Integer.MAX_VALUE / 2);
        if (f.max(ss, tt) != lows) return null;
        int[] out = new int[units];
        for (int u = 0; u < units; u++) {
            out[u] = -1;
            for (int p = 0; p < places && out[u] < 0; p++) {
                int e = unitEdge[u * places + p];
                if (e >= 0 && f.used(e)) out[u] = p;
            }
            if (out[u] < 0) return null;
        }
        return out;
    }

    /** A small max-flow by depth-first augmenting paths; the graphs here have a few dozen nodes. */
    private static final class Flow {
        private final List<int[]> edges = new ArrayList<>();   // {to, cap, rev}
        private final List<List<Integer>> out = new ArrayList<>();

        Flow(int nodes) {
            for (int i = 0; i < nodes; i++) out.add(new ArrayList<>());
        }

        int add(int from, int to, int cap) {
            int e = edges.size();
            edges.add(new int[]{to, cap, e + 1});
            edges.add(new int[]{from, 0, e});
            out.get(from).add(e);
            out.get(to).add(e + 1);
            return e;
        }

        boolean used(int e) { return edges.get(e)[1] == 0 && edges.get(edges.get(e)[2])[1] > 0; }

        int max(int s, int t) {
            int total = 0;
            while (true) {
                int got = push(s, t, Integer.MAX_VALUE, new boolean[out.size()]);
                if (got == 0) return total;
                total += got;
            }
        }

        private int push(int at, int t, int limit, boolean[] seen) {
            if (at == t) return limit;
            seen[at] = true;
            for (int e : out.get(at)) {
                int[] edge = edges.get(e);
                if (edge[1] <= 0 || seen[edge[0]]) continue;
                int got = push(edge[0], t, Math.min(limit, edge[1]), seen);
                if (got > 0) {
                    edge[1] -= got;
                    edges.get(edge[2])[1] += got;
                    return got;
                }
            }
            return 0;
        }
    }
}
