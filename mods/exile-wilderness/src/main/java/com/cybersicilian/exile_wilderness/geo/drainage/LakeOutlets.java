package com.cybersicilian.exile_wilderness.geo.drainage;

import java.util.Arrays;
import java.util.function.IntPredicate;

/**
 * Gives every lake one outlet. The flood crosses a filled basin in straight first-in, first-out lines to its spill
 * ({@link PriorityFlood}). Left alone, every cell on a lake's spill side would start its own line, and a lake that
 * stands below its brim (capped by depth or size, or sea water shut in by land) would pour out as a sheet of parallel
 * streams. Instead each pool (a connected set of flooded cells) drains out at the cell the flood reached first. The
 * way from there to the spill keeps the flood's parents. The pool's other cells run to that outlet, and the basin's
 * dry ground runs down into the pool, nearest first.
 *
 * <p>The globe tool mirrors this as {@code oneOutlet} in {@code tools/globe/js/drainage.js}. Pure: no Minecraft types.
 */
final class LakeOutlets {
    private static final int[] DI = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DJ = {0, 0, 1, -1, 1, -1, 1, -1};

    private LakeOutlets() {
    }

    /**
     * Re-points {@code parent} in place.
     *
     * @param order   the flood's cells in the order reached, each after its parent
     * @param basin   each cell's basin (an id its cells share), or -1 outside every basin
     * @param flooded whether a cell lies under a lake
     * @return the flood's cells ordered so each comes before its parent (heads first), for the passes downstream
     */
    static int[] route(DrainageGrid g, int[] parent, int[] order, int[] basin, IntPredicate flooded) {
        int n = g.cells();
        int[] rank = new int[n];
        Arrays.fill(rank, -1);
        for (int q = 0; q < order.length; q++) {
            rank[order[q]] = q;
        }
        int[] pool = new int[n];
        Arrays.fill(pool, -1);
        boolean[] keep = new boolean[n];
        boolean[] routed = new boolean[n];
        int[] queue = new int[n];
        for (int s = 0; s < n; s++) {
            if (pool[s] >= 0 || rank[s] < 0 || !flooded.test(s)) {
                continue;
            }
            // The pool's cells, and its outlet: the one the flood reached first.
            int size = 0;
            queue[size++] = s;
            pool[s] = s;
            int out = s;
            for (int h = 0; h < size; h++) {
                int c = queue[h];
                if (rank[c] < rank[out]) {
                    out = c;
                }
                for (int d = 0; d < DI.length; d++) {
                    int nb = neighbour(g, c, d);
                    if (nb >= 0 && pool[nb] < 0 && rank[nb] >= 0 && flooded.test(nb)) {
                        pool[nb] = s;
                        queue[size++] = nb;
                    }
                }
            }
            // The way out keeps its parents, all the way to the next pool or the sea: every cell on it was reached before
            // the outlet, so none is in this pool. A way that only stopped at the basin's edge could step out of the
            // basin and back in, and the dry-ground pass below would point that ground back into the pool: a loop.
            for (int p = parent[out]; p >= 0 && !flooded.test(p) && !keep[p]; p = parent[p]) {
                keep[p] = true;
            }
            // The pool runs to its outlet, nearest first.
            size = 0;
            queue[size++] = out;
            routed[out] = true;
            for (int h = 0; h < size; h++) {
                int c = queue[h];
                for (int d = 0; d < DI.length; d++) {
                    int nb = neighbour(g, c, d);
                    if (nb >= 0 && pool[nb] == s && !routed[nb]) {
                        routed[nb] = true;
                        parent[nb] = c;
                        queue[size++] = nb;
                    }
                }
            }
        }
        // The basin's dry ground runs down into its pool, nearest first.
        boolean[] seen = new boolean[n];
        int size = 0;
        for (int k = 0; k < n; k++) {
            if (pool[k] >= 0) {
                seen[k] = true;
                queue[size++] = k;
            }
        }
        for (int h = 0; h < size; h++) {
            int c = queue[h];
            for (int d = 0; d < DI.length; d++) {
                int nb = neighbour(g, c, d);
                if (nb >= 0 && !seen[nb] && !keep[nb] && rank[nb] >= 0 && basin[nb] == basin[c]) {
                    seen[nb] = true;
                    parent[nb] = c;
                    queue[size++] = nb;
                }
            }
        }
        return headsFirst(parent, order);
    }

    /** Kahn's order over the parent forest: a cell once everything that drains into it is placed. */
    private static int[] headsFirst(int[] parent, int[] order) {
        int[] kids = new int[parent.length];
        for (int cell : order) {
            if (parent[cell] >= 0) {
                kids[parent[cell]]++;
            }
        }
        int[] heads = new int[order.length];
        int m = 0;
        for (int cell : order) {
            if (kids[cell] == 0) {
                heads[m++] = cell;
            }
        }
        for (int q = 0; q < m; q++) {
            int p = parent[heads[q]];
            if (p >= 0 && --kids[p] == 0) {
                heads[m++] = p;
            }
        }
        if (m != order.length) {
            throw new IllegalStateException("drainage routes loop: " + (order.length - m) + " cells never reach the sea");
        }
        return heads;
    }

    private static int neighbour(DrainageGrid g, int c, int d) {
        int i = g.col(c) + DI[d];
        int j = g.row(c) + DJ[d];
        return g.inside(i, j) ? g.index(i, j) : -1;
    }
}
