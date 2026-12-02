package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.Optional;

/**
 * Rivers the terrain's own biomes draw (Ground.RIVER): the drainage plan doesn't know them, and region claims stop at
 * them, so many borders follow one. How wide one is where a line crosses it, and how narrow it runs through a point,
 * read by stepping {@code scan} blocks at a time. Widths are in the world's own blocks: what a ford or a bridge spans.
 * Pure: the terrain's ground is all it reads.
 */
final class RiverGround {
    /** A stretch of river ground across a line: how wide, and its middle. */
    record Run(double width, int x, int z) {
    }

    /** Headings a point's width is read along: east, south and the two diagonals (a river runs across one of them). */
    private static final double[][] HEADINGS = {{1, 0}, {0, 1}, {Math.sqrt(0.5), Math.sqrt(0.5)},
            {Math.sqrt(0.5), -Math.sqrt(0.5)}};

    private RiverGround() {
    }

    /** The widest stretch of river ground on the line from a to b; empty when the line crosses none. */
    static Optional<Run> widest(Terrain t, double ax, double az, double bx, double bz, int scan) {
        double len = Math.hypot(bx - ax, bz - az);
        int n = Math.max(1, (int) Math.ceil(len / scan));
        double spacing = len / n;
        Run best = null;
        int start = -1;
        for (int s = 0; s <= n + 1; s++) {
            boolean wet = s <= n && t.ground(at(ax, bx, s, n), at(az, bz, s, n)) == Ground.RIVER;
            if (wet && start < 0) {
                start = s;
            } else if (!wet && start >= 0) {
                double width = Math.max(1, (s - start) * spacing);
                int mid = (start + s - 1) / 2;
                if (best == null || width > best.width()) {
                    best = new Run(width, at(ax, bx, mid, n), at(az, bz, mid, n));
                }
                start = -1;
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * The river ground through (x, z) along its narrowest heading, read out to reach blocks either way: how wide the
     * river runs there and the middle of that crossing. Empty when (x, z) is not river ground.
     */
    static Optional<Run> across(Terrain t, int x, int z, int reach, int scan) {
        if (t.ground(x, z) != Ground.RIVER) {
            return Optional.empty();
        }
        Run best = null;
        for (double[] h : HEADINGS) {
            int fwd = extent(t, x, z, h[0], h[1], reach, scan);
            int back = extent(t, x, z, -h[0], -h[1], reach, scan);
            double width = (fwd + back + 1) * (double) scan;
            if (best == null || width < best.width()) {
                double mid = (fwd - back) / 2.0 * scan;
                best = new Run(width, (int) Math.floor(x + h[0] * mid), (int) Math.floor(z + h[1] * mid));
            }
        }
        return Optional.of(best);
    }

    /** How many steps of river ground run on from (x, z) along a heading before the bank, up to reach. */
    private static int extent(Terrain t, int x, int z, double dx, double dz, int reach, int scan) {
        int steps = 0;
        for (int s = 1; s * scan <= reach; s++) {
            if (t.ground((int) Math.floor(x + dx * s * scan), (int) Math.floor(z + dz * s * scan)) != Ground.RIVER) {
                break;
            }
            steps = s;
        }
        return steps;
    }

    private static int at(double a, double b, int s, int n) {
        return (int) Math.floor(a + (b - a) * s / n);
    }
}
