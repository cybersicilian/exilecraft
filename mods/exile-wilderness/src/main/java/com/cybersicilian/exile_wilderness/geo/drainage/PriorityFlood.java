package com.cybersicilian.exile_wilderness.geo.drainage;

import java.util.Arrays;

/**
 * Priority-flood (Barnes, Lehman and Mulla, 2014) from the sea inward. Every cell gets the water top it would stand at
 * if every basin were filled to its brim (its fill: the lowest pass on the way out to the sea, read on each cell's
 * {@link DrainageGrid#top}) and the neighbour that way lies (its parent), so following parents from any cell walks to
 * the sea over the lowest ground there is. Cells on flat ground or in a filled basin are reached in first-in,
 * first-out order, so a path across a flat runs straight to where it spills.
 *
 * <p>Heights are whole blocks, so the queue is a row of buckets, one per height, and a flood of the whole grid is
 * linear in its cells. Pure: no Minecraft types.
 */
public final class PriorityFlood {
    /** No parent: the cell is open sea. */
    public static final int SEA = -1;

    private static final int[] DI = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DJ = {0, 0, 1, -1, 1, -1, 1, -1};

    /**
     * @param parent each cell's next cell toward the sea, or {@link #SEA}
     * @param fill   the height water at the cell would have to rise to to reach the sea (the sea's top for open sea)
     * @param order  the cells in the order they were reached: every cell comes after its parent
     */
    public record Result(int[] parent, int[] fill, int[] order) {
    }

    private PriorityFlood() {
    }

    public static Result run(DrainageGrid g) {
        int n = g.cells();
        int[] parent = new int[n];
        int[] fill = new int[n];
        int[] order = new int[n];
        int reached = 0;
        boolean[] seen = new boolean[n];
        int sea = g.seaLevel() - 1;
        int lo = sea;
        int hi = sea;
        for (int k = 0; k < n; k++) {
            int h = g.top(k);
            lo = Math.min(lo, h);
            hi = Math.max(hi, h);
        }
        Buckets queue = new Buckets(lo, hi);
        for (int k = 0; k < n; k++) {
            if (g.sink(k)) {
                seen[k] = true;
                parent[k] = SEA;
                fill[k] = sea;
                order[reached++] = k;
                if (bordersLand(g, k)) {
                    queue.push(sea, k);
                }
            }
        }
        while (!queue.isEmpty()) {
            int c = queue.pop();
            int ci = g.col(c);
            int cj = g.row(c);
            for (int d = 0; d < DI.length; d++) {
                int ni = ci + DI[d];
                int nj = cj + DJ[d];
                if (!g.inside(ni, nj)) {
                    continue;
                }
                int nb = g.index(ni, nj);
                if (seen[nb]) {
                    continue;
                }
                seen[nb] = true;
                parent[nb] = c;
                fill[nb] = Math.max(g.top(nb), fill[c]);
                order[reached++] = nb;
                queue.push(fill[nb], nb);
            }
        }
        if (reached < n) {
            order = Arrays.copyOf(order, reached); // only a grid with no sea leaves cells unreached
        }
        return new Result(parent, fill, order);
    }

    private static boolean bordersLand(DrainageGrid g, int k) {
        int i = g.col(k);
        int j = g.row(k);
        for (int d = 0; d < DI.length; d++) {
            int ni = i + DI[d];
            int nj = j + DJ[d];
            if (g.inside(ni, nj) && !g.sink(g.index(ni, nj))) {
                return true;
            }
        }
        return false;
    }

    /** A monotone bucket queue: keys never fall below the last one popped, as a flood's fills never do. */
    private static final class Buckets {
        private final int base;
        private final int[][] items;
        private final int[] head;
        private final int[] tail;
        private int cursor;
        private int count;

        Buckets(int lo, int hi) {
            base = lo;
            int span = hi - lo + 1;
            items = new int[span][];
            head = new int[span];
            tail = new int[span];
        }

        void push(int key, int value) {
            int b = key - base;
            int[] row = items[b];
            if (row == null) {
                row = items[b] = new int[16];
            } else if (tail[b] == row.length) {
                if (head[b] > row.length / 2) { // reclaim what was popped before growing
                    System.arraycopy(row, head[b], row, 0, tail[b] - head[b]);
                    tail[b] -= head[b];
                    head[b] = 0;
                } else {
                    row = items[b] = Arrays.copyOf(row, row.length * 2);
                }
            }
            row[tail[b]++] = value;
            count++;
            cursor = Math.min(cursor, b);
        }

        int pop() {
            while (head[cursor] == tail[cursor]) {
                cursor++;
            }
            count--;
            return items[cursor][head[cursor]++];
        }

        boolean isEmpty() {
            return count == 0;
        }
    }
}
