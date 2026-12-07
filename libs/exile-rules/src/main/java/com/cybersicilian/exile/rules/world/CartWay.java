package com.cybersicilian.exile.rules.world;

/**
 * The level of a way a cart can take over the land (Ian, 2026-12-02): it starts where it is pinned (a door's
 * threshold) and never rises or falls more than {@code grade} from one cell to the next, so with heights in half
 * blocks and a grade of one, every step is a slab. Where the land is steeper the way is cut into it and built up over
 * it, half and half: its level runs midway between the highest it could be with only cutting and the lowest with only
 * filling, so the cut and the fill balance as a road builder's do. Pure: the caller reads the land and lays the way.
 */
public final class CartWay {
    private CartWay() {
    }

    /**
     * The way's level in each cell, given the land's level along it (both in the same unit), pinned to {@code start}
     * at cell 0, changing by at most {@code grade} a cell.
     */
    public static int[] profile(int[] land, int start, int grade) {
        if (grade < 1) {
            throw new IllegalArgumentException("a grade of " + grade);
        }
        int n = land.length;
        long[] cut = new long[n];  // the highest level under the land everywhere that keeps to the grade
        long[] fill = new long[n]; // the lowest level over the land everywhere that keeps to the grade
        for (int k = 0; k < n; k++) {
            cut[k] = k == 0 ? land[0] : Math.min(land[k], cut[k - 1] + grade);
            fill[k] = k == 0 ? land[0] : Math.max(land[k], fill[k - 1] - grade);
        }
        for (int k = n - 2; k >= 0; k--) {
            cut[k] = Math.min(cut[k], cut[k + 1] + grade);
            fill[k] = Math.max(fill[k], fill[k + 1] - grade);
        }
        int[] way = new int[n];
        for (int k = 0; k < n; k++) {
            long mid = Math.floorDiv(cut[k] + fill[k], 2);
            long reach = (long) grade * k; // how far the pin lets it be by cell k
            way[k] = (int) Math.max(start - reach, Math.min(start + reach, mid));
        }
        return way;
    }

    /**
     * One cell of a ramped way. {@code floor} is the top of the full block under it. A level cell is walked on that
     * block; a ramp cell carries piece {@code piece} (1 at the foot, {@code run} against the step) of a ramp sitting on
     * it, which climbs one block over its {@code run} cells toward later cells ({@code climb} +1) or earlier ones (-1).
     */
    public record Cell(int floor, int piece, int climb) {
        public boolean ramp() {
            return piece > 0;
        }
    }

    /**
     * The way laid in whole blocks and ramps (Ian, 2026-12-03: "use the cart ramps (4 long x 1 down for gradients
     * rather than stairs)"): every change of level is one ramp, {@code run} cells long and one block high, and
     * nothing else. {@code land} is the land's floor in each cell, {@code start} the floor the way is pinned to
     * before cell 0 (a door's threshold); no ramp may cover a cell {@code level} marks (a ruin's middle row, an
     * arch). Of all such ways it takes the one nearest the land, cut and fill counted alike, so they balance, with
     * the fewest ramps among equals.
     */
    public static Cell[] ramped(int[] land, int start, int run, boolean[] level) {
        if (run < 1) {
            throw new IllegalArgumentException("a run of " + run);
        }
        int n = land.length;
        int lo = start;
        int hi = start;
        for (int h : land) {
            lo = Math.min(lo, h);
            hi = Math.max(hi, h);
        }
        int span = hi - lo + 1;
        long unit = 2L * run; // costs in 1/(2 run) of a block: a ramp cell is weighed at its middle
        long weight = n + 1;  // more than the most ramps the way can hold, so a ramp only ever breaks a tie
        long[][] best = new long[n + 1][span]; // the least cost from cell k on, entering it at floor lo + i
        int[][] move = new int[n][span];       // 0 level, +1 a ramp up, -1 a ramp down
        for (int k = n - 1; k >= 0; k--) {
            for (int i = 0; i < span; i++) {
                long flat = weight * unit * Math.abs(i + lo - land[k]) + best[k + 1][i];
                best[k][i] = flat;
                move[k][i] = 0;
                if (k + run > n || covers(level, k, run)) {
                    continue;
                }
                for (int climb = -1; climb <= 1; climb += 2) {
                    int j = i + climb;
                    if (j < 0 || j >= span) {
                        continue;
                    }
                    long cost = 1 + best[k + run][j]; // one ramp more breaks a tie
                    for (int c = 0; c < run; c++) {
                        long mid = unit * (i + lo) + climb * (2L * c + 1); // its surface at the cell's middle
                        cost += weight * Math.abs(mid - unit * land[k + c]);
                    }
                    if (cost < best[k][i]) {
                        best[k][i] = cost;
                        move[k][i] = climb;
                    }
                }
            }
        }
        Cell[] way = new Cell[n];
        int i = start - lo;
        for (int k = 0; k < n; ) {
            int climb = move[k][i];
            if (climb == 0) {
                way[k++] = new Cell(i + lo, 0, 0);
                continue;
            }
            int floor = i + lo + Math.min(climb, 0); // a ramp down sits on the lower floor
            for (int c = 0; c < run; c++) {
                way[k + c] = new Cell(floor, climb > 0 ? c + 1 : run - c, climb);
            }
            k += run;
            i += climb;
        }
        return way;
    }

    /**
     * The cell nearest {@code want}, no more than {@code shift} away (the nearer side first, earlier cells on a tie),
     * where the way lies level from {@code reach} cells before it to {@code reach} after, all inside the way, and
     * {@code ok} accepts it; -1 if there is none. It seats what stands beside a way (a ruin's pad, a gate) where the
     * way already runs level, rather than holding the way level where the thing was meant to go.
     */
    public static int nearestLevel(Cell[] way, int want, int shift, int reach, java.util.function.IntPredicate ok) {
        for (int d = 0; d <= shift; d++) {
            for (int k : d == 0 ? new int[] {want} : new int[] {want - d, want + d}) {
                if (k - reach >= 0 && k + reach < way.length && level(way, k - reach, k + reach) && ok.test(k)) {
                    return k;
                }
            }
        }
        return -1;
    }

    private static boolean level(Cell[] way, int from, int to) {
        for (int k = from; k <= to; k++) {
            if (way[k].ramp()) {
                return false;
            }
        }
        return true; // cells with no ramp between them share a floor
    }

    private static boolean covers(boolean[] level, int k, int run) {
        if (level == null) {
            return false;
        }
        for (int c = k; c < k + run && c < level.length; c++) {
            if (level[c]) {
                return true;
            }
        }
        return false;
    }
}
