package com.cybersicilian.exile.rules.district;

/**
 * A drawn road's grade (docs/plans/districts.md § 6, D4, #2446): the height its surface is laid at along the line,
 * from the ground's. A road climbs at most one block per {@link #RAMP} cells, where a ramp unit takes it up; steeper
 * ground is cut and filled to that slope, as near the ground as it can stay. A climb and the next fall or climb stand
 * at least a ramp apart, and a fall followed by a climb two ramps apart, so no two ramps share a cell. No Minecraft
 * types: heights are the surface block's y.
 */
public final class RoadGrade {
    /** Cells per block of climb: one Exile Ramps unit. */
    public static final int RAMP = 4;

    private RoadGrade() {}

    /** One cell of the road: its surface height, and if a ramp lies on it, its part (0 at the top) and which way it climbs. */
    public record Cell(int height, int part, int climb) {
        public boolean ramp() { return climb != 0; }
    }

    /** The surface height at each cell for ground heights {@code ground} along the line. */
    public static int[] grade(int[] ground) {
        int n = ground.length;
        int[] out = new int[n];
        if (n == 0) return out;
        // Midway between the highest and the lowest profile of that slope the ground allows: cut matches fill.
        double[] f = new double[n];
        for (int i = 0; i < n; i++) {
            double up = Double.MAX_VALUE, down = -Double.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                double run = Math.abs(i - j) / (double) RAMP;
                up = Math.min(up, ground[j] + run);
                down = Math.max(down, ground[j] - run);
            }
            f[i] = (up + down) / 2;
        }
        out[0] = (int) Math.round(f[0]);
        int last = -2 * RAMP, lastDir = 0;
        for (int i = 1; i < n; i++) {
            double d = f[i] - out[i - 1];
            int dir = d >= 0.75 ? 1 : d <= -0.75 ? -1 : 0;
            int gap = dir == 1 && lastDir == -1 ? 2 * RAMP : RAMP;
            if (dir != 0 && i - last >= gap) {
                out[i] = out[i - 1] + dir;
                last = i;
                lastDir = dir;
            } else {
                out[i] = out[i - 1];
            }
        }
        return out;
    }

    /**
     * Each cell with its ramp: a climb from cell {@code i} to {@code i + 1} lays a ramp on cells {@code i - 3 .. i}
     * (its top beside the higher cell), climbing forward; a fall from {@code i} to {@code i + 1} lays one on cells
     * {@code i + 1 .. i + 4}, climbing back. A ramp sits on top of its cells' surface.
     */
    public static Cell[] cells(int[] grade) {
        int n = grade.length;
        int[] part = new int[n], climb = new int[n];
        for (int i = 0; i + 1 < n; i++) {
            int step = grade[i + 1] - grade[i];
            for (int k = 0; k < RAMP && step != 0; k++) {
                int at = step > 0 ? i - k : i + 1 + k;
                if (at < 0 || at >= n) continue;
                part[at] = k;
                climb[at] = step > 0 ? 1 : -1;
            }
        }
        Cell[] out = new Cell[n];
        for (int i = 0; i < n; i++) out[i] = new Cell(grade[i], part[i], climb[i]);
        return out;
    }
}
