package com.cybersicilian.exile_core.world.gen;

import java.util.Arrays;

/**
 * Fits a town's ground to houses of any size and place (wayworks town_build, 2026-12-17). Its plan marks every column
 * that must keep one height with its neighbours; each joined patch of them (a house with its eaves, a garden, a well)
 * takes one floor from the terraces, and streets and yards between slope at most a block a step to meet them.
 * Heights are relative, in the plan's coordinates.
 */
final class HouseGrades {
    private static final int FAR = 1 << 20;

    private HouseGrades() {}

    /** Changes {@code grade} (one height a column, rows of {@code width}) so that no patch is split or out of reach. */
    static void fit(int width, boolean[] level, int[] grade) {
        int n = grade.length;
        int[] patch = new int[n], queue = new int[n];
        Arrays.fill(patch, -1);
        int patches = 0;
        int[] floor = new int[n];
        for (int s = 0; s < n; s++) {
            if (!level[s] || patch[s] >= 0) continue;
            int head = 0, tail = 0, x0 = width, x1 = 0, z0 = n, z1 = 0;
            patch[queue[tail++] = s] = patches;
            while (head < tail) {
                int i = queue[head++], x = i % width, z = i / width;
                x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
                for (int j : new int[]{x > 0 ? i - 1 : -1, x < width - 1 ? i + 1 : -1, i - width, i + width}) {
                    if (j >= 0 && j < n && level[j] && patch[j] < 0) patch[queue[tail++] = j] = patches;
                }
            }
            floor[patches++] = grade[(z0 + z1) / 2 * width + (x0 + x1) / 2];
        }
        // A patch too high to be walked to from another comes down until it is in reach.
        int[] high = new int[n], low = new int[n];
        for (boolean moved = true; moved; ) {
            moved = false;
            for (int i = 0; i < n; i++) high[i] = patch[i] < 0 ? FAR : floor[patch[i]];
            spread(width, high, 1);
            for (int i = 0; i < n; i++) {
                if (patch[i] >= 0 && high[i] < floor[patch[i]]) {
                    floor[patch[i]] = high[i];
                    moved = true;
                }
            }
        }
        for (int i = 0; i < n; i++) low[i] = patch[i] < 0 ? -FAR : floor[patch[i]];
        spread(width, low, -1);
        for (int i = 0; i < n; i++) grade[i] = Math.max(low[i], Math.min(high[i], grade[i]));
    }

    /** Each column at most a block above (way 1) or at least a block below (way -1) its neighbours' bound. */
    private static void spread(int width, int[] bound, int way) {
        int n = bound.length;
        for (int i = 0; i < n; i++) {
            if (i % width > 0) tighten(bound, i, i - 1, way);
            if (i >= width) tighten(bound, i, i - width, way);
        }
        for (int i = n - 1; i >= 0; i--) {
            if (i % width < width - 1) tighten(bound, i, i + 1, way);
            if (i + width < n) tighten(bound, i, i + width, way);
        }
    }

    private static void tighten(int[] bound, int i, int j, int way) {
        bound[i] = way > 0 ? Math.min(bound[i], bound[j] + 1) : Math.max(bound[i], bound[j] - 1);
    }
}
