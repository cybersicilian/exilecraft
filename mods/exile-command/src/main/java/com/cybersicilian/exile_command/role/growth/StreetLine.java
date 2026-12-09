package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * A town street's line as people would walk it (#2816): from its start on in one of the four sides, bending sideways
 * at a knot every {@link #KNOT} blocks to the ground that climbs least, as the roads between towns do (Commons'
 * {@code RoutePlanner}: a rise costs by its square, water costs a lot, a gentle seeded wander keeps even flat ground
 * from running ruler-straight). A street is short and lined with houses, so it keeps to its side: each knot swings at
 * most {@link #SWING} blocks from the last and never more than {@link #MEANDER} from the straight line. No Minecraft
 * world calls: the ground comes through {@link TownPlan.Ground}, at generation or live.
 */
final class StreetLine {
    /** Blocks along between bends, the most a knot swings from the last, and the widest the street strays. */
    static final int KNOT = 8, SWING = 2, MEANDER = 6;
    /** A knot's cost: per block of rise squared, per block of swing, for wet ground, and the wander's most. */
    static final double CLIMB = 1.0, TURN = 0.5, WET = 64, WANDER = 0.6;

    final int[] start;
    final int side;
    /** The sideways offset at each knot, a quarter turn clockwise of {@code side} positive; knot 0 is the start. */
    final int[] swing;

    private StreetLine(int[] start, int side, int[] swing) {
        this.start = start;
        this.side = side;
        this.swing = swing;
    }

    /** The street from {@code start} in {@code side} for {@code length} blocks over {@code ground}, its wander drawn from {@code seed}. */
    static StreetLine plan(int[] start, int side, int length, TownPlan.Ground ground, long seed) {
        int knots = Math.max(1, (length + KNOT - 1) / KNOT);
        int[] swing = new int[knots + 1];
        SplittableRandom rng = new SplittableRandom(seed);
        int perp = (side + 1) % 4;
        int y = ground.surface(start[0], start[1]);
        for (int k = 1; k <= knots; k++) {
            int prev = swing[k - 1], best = prev, bestY = y;
            double least = Double.MAX_VALUE;
            for (int o = prev - SWING; o <= prev + SWING; o++) {
                if (Math.abs(o) > MEANDER) continue;
                int x = start[0] + Sites.DX[side] * k * KNOT + Sites.DX[perp] * o;
                int z = start[1] + Sites.DZ[side] * k * KNOT + Sites.DZ[perp] * o;
                int h = ground.surface(x, z);
                double cost = CLIMB * (h - y) * (h - y) + TURN * Math.abs(o - prev) + (ground.wet(x, z) ? WET : 0)
                        + WANDER * rng.nextDouble();
                if (cost < least) {
                    least = cost;
                    best = o;
                    bestY = h;
                }
            }
            swing[k] = best;
            y = bestY;
        }
        return new StreetLine(start, side, swing);
    }

    /** The point {@code n} blocks along: the swing between its knots, straight on past the last one. */
    int[] point(int n) {
        int k = Math.floorDiv(n, KNOT), f = Math.floorMod(n, KNOT);
        int off;
        if (n <= 0) off = 0;
        else if (k >= swing.length - 1) off = swing[swing.length - 1];
        else off = swing[k] + Math.round((float) (swing[k + 1] - swing[k]) * f / KNOT);
        int perp = (side + 1) % 4;
        return new int[] {start[0] + Sites.DX[side] * n + Sites.DX[perp] * off, start[1] + Sites.DZ[side] * n + Sites.DZ[perp] * off};
    }

    /** The line from the start to {@code n} along, as points: the start, each knot before {@code n}, and the point at {@code n}. */
    List<int[]> line(int n) {
        List<int[]> out = new ArrayList<>();
        out.add(start);
        for (int k = 1; k * KNOT < n && k < swing.length; k++) out.add(point(k * KNOT));
        out.add(point(Math.max(0, n)));
        return out;
    }
}
