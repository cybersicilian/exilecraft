package com.cybersicilian.exile_wilderness.geo.drainage;

/**
 * Where a stream steps down, what spills over the lower water, per column of a painted box: 0 nothing, 1 to 7 a sheet
 * of flowing water of that amount, {@link #FALL} a curtain from the higher water beside it (whose top is in from). A
 * step of one block runs on as a sheet over the lower water, thinning one level a block as flowing water does; a step
 * of two or more falls, and its landing runs on the same way. Each column gets its fullest neighbour's amount less
 * one, which is what vanilla's spreading would give it, so the water laid from it holds still.
 *
 * <p>Worked out over the painted plan alone, never the ground, so a sheet that crosses a chunk edge is the same on
 * both sides; the box must reach {@link #REACH} blocks past the columns that use it. Pure: no Minecraft types.
 *
 * @param amount per column of the box, as above
 * @param from   per falling column, the higher water's top it falls from
 */
public record SpillPlan(byte[] amount, int[] from) {
    /** How far past a chunk the plan must be painted: a sheet runs seven blocks, plus the step it falls from. */
    public static final int REACH = 8;
    /** A fall: the column takes a curtain from the upper water's top down to its own. */
    public static final byte FALL = 8;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};

    public static SpillPlan of(Channel.Columns cols) {
        return of(cols, 1);
    }

    /**
     * The same for a fluid that thins drop levels a block as it spreads: 1 for water, 2 for lava in the overworld
     * (sheets of 6, 4 and 2 below a one-block step).
     */
    public static SpillPlan of(Channel.Columns cols, int drop) {
        int n = cols.w * cols.h;
        byte[] amount = new byte[n];
        int[] from = new int[n];
        int[][] queue = new int[FALL + 1][n]; // a column joins each amount's queue at most once
        int[] size = new int[FALL + 1];
        for (int k = 0; k < n; k++) {
            if (!stream(cols, k)) {
                continue;
            }
            int up = Integer.MIN_VALUE;
            for (int d = 0; d < 4; d++) {
                int nk = beside(cols, k, d);
                if (nk >= 0 && stream(cols, nk) && cols.level[nk] > cols.level[k]) {
                    up = Math.max(up, cols.level[nk]);
                }
            }
            if (up != Integer.MIN_VALUE) {
                amount[k] = (byte) (up - cols.level[k] >= 2 ? FALL : 8 - drop);
                from[k] = up;
                queue[amount[k]][size[amount[k]]++] = k;
            }
        }
        for (int a = FALL; a > drop; a--) { // fullest first, so each column keeps its fullest neighbour's amount less drop
            for (int q = 0; q < size[a]; q++) {
                int k = queue[a][q];
                if (amount[k] != a) {
                    continue;
                }
                for (int d = 0; d < 4; d++) {
                    int nk = beside(cols, k, d);
                    if (nk >= 0 && stream(cols, nk) && cols.level[nk] == cols.level[k] && amount[nk] < a - drop) {
                        amount[nk] = (byte) (a - drop);
                        queue[a - drop][size[a - drop]++] = nk;
                    }
                }
            }
        }
        return new SpillPlan(amount, from);
    }

    private static boolean stream(Channel.Columns cols, int k) {
        return cols.level[k] != DrainagePlan.DRY && cols.lake[k] == DrainagePlan.DRY;
    }

    private static int beside(Channel.Columns cols, int k, int d) {
        int x = k % cols.w + DX[d];
        int z = k / cols.w + DZ[d];
        return x < 0 || z < 0 || x >= cols.w || z >= cols.h ? -1 : z * cols.w + x;
    }
}
