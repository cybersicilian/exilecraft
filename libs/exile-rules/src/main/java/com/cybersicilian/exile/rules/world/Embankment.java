package com.cybersicilian.exile.rules.world;

import com.cybersicilian.exile.rules.world.WayOut.Land;
import java.util.Arrays;

/**
 * Earth banked round a footing that stands over the land (Ian, 2026-12-02). A building that takes its floor from one
 * column stands, on a knoll or over a slope, on a sheer pillar of foundation. The bank leans on the footing's edge: its
 * first ring is level with the floor, and it falls a block for each block out until it meets the ground. So it follows
 * the land's contours, short where the land is near the floor and long where it falls away. The bank measures true
 * distance, so its corners round off, and neighbours differ by a block at most, so it can be walked down. Ground at or
 * over the bank is left as it is, and the bank stops {@code reach} blocks out. Pure: the caller reads the land and lays
 * the soil.
 */
public final class Embankment {
    /** A column the bank leaves as it is: the footing itself, ground at or over the bank, or too far out. */
    public static final int NONE = Integer.MIN_VALUE;

    private Embankment() {
    }

    /**
     * Each column's bank top, row by row as in {@code land}: the height earth is heaped to over its ground, or
     * {@link #NONE}. {@code footing} holds the floor of each column the building stands on, and NONE everywhere else.
     */
    public static int[] heap(Land land, int[] footing, int reach) {
        if (footing.length != land.top().length) {
            throw new IllegalArgumentException("footing of " + footing.length + " for " + land.top().length + " columns");
        }
        int[] edge = edge(land, footing);
        int[] bank = new int[footing.length];
        Arrays.fill(bank, NONE);
        int w = land.width();
        for (int i = 0; i < bank.length; i++) {
            if (footing[i] != NONE) {
                continue;
            }
            int x = i % w;
            int z = i / w;
            int best = NONE;
            for (int e : edge) {
                int dx = e % w - x;
                int dz = e / w - z;
                if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
                    continue;
                }
                double out = Math.sqrt(dx * dx + dz * dz);
                if (out <= reach) {
                    best = Math.max(best, footing[e] + 1 - (int) Math.ceil(out));
                }
            }
            if (best != NONE && best > land.top()[i]) {
                bank[i] = best;
            }
        }
        return bank;
    }

    /** The footing's edge: its columns with a side open to the land (only these can be nearest a column outside). */
    private static int[] edge(Land land, int[] footing) {
        int w = land.width();
        int d = land.depth();
        int[] edge = new int[footing.length];
        int n = 0;
        for (int i = 0; i < footing.length; i++) {
            if (footing[i] == NONE) {
                continue;
            }
            int x = i % w;
            int z = i / w;
            boolean open = x > 0 && footing[i - 1] == NONE || x < w - 1 && footing[i + 1] == NONE
                    || z > 0 && footing[i - w] == NONE || z < d - 1 && footing[i + w] == NONE;
            if (open) {
                edge[n++] = i;
            }
        }
        return Arrays.copyOf(edge, n);
    }
}
