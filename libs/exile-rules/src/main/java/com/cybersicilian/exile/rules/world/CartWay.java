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
}
