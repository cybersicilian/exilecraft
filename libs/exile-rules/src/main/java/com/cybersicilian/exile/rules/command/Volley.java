package com.cybersicilian.exile.rules.command;

import java.util.Optional;

/**
 * The volley order (Exile Command, #1048; docs/invasions-and-command.md § "From Villager Recruits"): archers loose
 * together at a spot on the ground in a high arc, for a crowd behind a wall where no one mob can be picked. Every
 * volleying unit in the world looses on the same beat, so a line of archers fires as one. The arc is found by flying
 * an arrow the way Minecraft does (each tick: move, slow by {@link #DRAG}, fall by {@link #GRAVITY}) and taking the
 * steep solution, so it drops onto the spot over cover rather than skimming at it.
 */
public final class Volley {
    /** Ticks between loosings: a skeleton's pace, the shot cooldown of ordered archers. */
    public static final int BEAT = 30;
    /** Furthest a spot may be (horizontally) from an archer that looses at it; further out it walks nearer first. */
    public static final double REACH = 24;
    /** Arrow speed in blocks per tick, a skeleton's. */
    public static final double SPEED = 1.6;
    /** Scatter, as Minecraft's projectile inaccuracy: a volley rains over a few blocks, not one. */
    public static final float SPREAD = 6;
    static final double GRAVITY = 0.05, DRAG = 0.99;
    private static final double STEEPEST = 88, SHALLOWEST = 45;
    private static final int MAX_TICKS = 400;

    private Volley() {
    }

    /** Whether volleying units loose on this game tick: every {@link #BEAT} ticks, all at once. */
    public static boolean looses(long gameTime) {
        return Math.floorMod(gameTime, BEAT) == 0;
    }

    /** Whether a spot this far off (blocks, horizontally) is within an archer's {@link #REACH}. */
    public static boolean inReach(double dx, double dz) {
        return dx * dx + dz * dz <= REACH * REACH;
    }

    /**
     * The direction (a unit vector {x, y, z}) to loose an arrow at {@code speed} so it comes down at a spot
     * {@code dx, dy, dz} away, on the steep arc no lower than 45 degrees; empty when the spot is out of
     * {@link #REACH} or the arrow can't get there. A spot almost underfoot gets the steepest arc (88 degrees), landing a little past it.
     */
    public static Optional<double[]> aim(double dx, double dy, double dz, double speed) {
        double d = Math.hypot(dx, dz);
        if (d > REACH) return Optional.empty();
        double prev = STEEPEST;
        if (landing(prev, dy, speed) >= d) return Optional.of(direction(prev, dx, dz, d));
        for (double deg = STEEPEST - 1; deg >= SHALLOWEST; deg--) {
            if (landing(deg, dy, speed) < d) {
                prev = deg;
                continue;
            }
            double lo = deg, hi = prev; // lands at or past d at lo, short of it at hi
            for (int i = 0; i < 20; i++) {
                double mid = (lo + hi) / 2;
                if (landing(mid, dy, speed) >= d) lo = mid;
                else hi = mid;
            }
            return Optional.of(direction(lo, dx, dz, d));
        }
        return Optional.empty();
    }

    /**
     * How far (horizontally) an arrow loosed at {@code degrees} above level comes down through the height {@code dy}
     * (relative to where it was loosed), or -1 when it never comes down through it from above.
     */
    static double landing(double degrees, double dy, double speed) {
        double a = Math.toRadians(degrees);
        double x = 0, y = 0, vx = speed * Math.cos(a), vy = speed * Math.sin(a);
        for (int t = 0; t < MAX_TICKS; t++) {
            double nx = x + vx, ny = y + vy;
            if (vy < 0) {
                if (y < dy) return -1;
                if (ny <= dy) return x + (nx - x) * (y - dy) / (y - ny);
            }
            x = nx;
            y = ny;
            vx *= DRAG;
            vy = vy * DRAG - GRAVITY;
        }
        return -1;
    }

    private static double[] direction(double degrees, double dx, double dz, double d) {
        double a = Math.toRadians(degrees), flat = Math.cos(a);
        if (d < 1e-6) return new double[] {flat, Math.sin(a), 0};
        return new double[] {flat * dx / d, Math.sin(a), flat * dz / d};
    }
}
