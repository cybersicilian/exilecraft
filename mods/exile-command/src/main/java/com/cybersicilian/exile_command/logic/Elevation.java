package com.cybersicilian.exile_command.logic;

import java.util.Arrays;

/**
 * How high a post stands over the land around it: its height minus the median ground height sampled on a ring
 * around it. The ring is wide enough that the tower under the post isn't sampled, and the median ignores a few
 * neighbouring houses or a pond.
 */
public final class Elevation {
    /** Ring radius and sample count used by the post. */
    public static final int RING = 16;
    public static final int SAMPLES = 16;

    private Elevation() {
    }

    public static int median(int[] heights) {
        if (heights.length == 0) throw new IllegalArgumentException("no samples");
        int[] s = heights.clone();
        Arrays.sort(s);
        int m = s.length / 2;
        return s.length % 2 == 1 ? s[m] : Math.floorDiv(s[m - 1] + s[m], 2);
    }

    /** Height of {@code y} above the median of {@code ground} (heights of the first free cell above the surface). */
    public static int above(int y, int[] ground) {
        return y - median(ground);
    }

    /** Ring sample offsets {dx, dz}, evenly round the circle. */
    public static int[][] ring() {
        int[][] out = new int[SAMPLES][];
        for (int i = 0; i < SAMPLES; i++) {
            double a = 2 * Math.PI * i / SAMPLES;
            out[i] = new int[] {(int) Math.round(Math.cos(a) * RING), (int) Math.round(Math.sin(a) * RING)};
        }
        return out;
    }
}
