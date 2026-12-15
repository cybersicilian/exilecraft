package com.cybersicilian.exile_frontier.boss.echoes;

import java.util.List;

/**
 * The way-out check (docs/bosses/21-echoes.md § Shared boss primitives; #3111): before a strike is committed, every
 * player must have a 2 × 2 cell of ground, clear of every pending strike and of the new one, within the distance they
 * can walk before it lands. The Fall's ghost asks it before each move and waits if the answer is no; the Chord asks it
 * of the ground a circle is planted on.
 */
final class SafeCell {
    /** A walk, in blocks a tick: under a player's 0.216, so the check holds for someone who starts a moment late. */
    static final double WALK = 0.2;
    /** The furthest a way out is looked for, in blocks. */
    static final int FAR = 16;

    private SafeCell() {
    }

    /** The ground a strike covers, seen from above. */
    @FunctionalInterface
    interface Hazard {
        boolean covers(double x, double z);
    }

    /** Where there is floor to stand on. */
    @FunctionalInterface
    interface Ground {
        boolean solid(double x, double z);
    }

    /** Whether the 2 × 2 cell centred on {@code x z} is floor and clear of every hazard. */
    static boolean clear(double x, double z, List<Hazard> hazards, Ground ground) {
        for (int i = 0; i < 5; i++) {
            double cx = x + (i == 0 ? 0.0 : (i & 1) == 0 ? 1.0 : -1.0), cz = z + (i == 0 ? 0.0 : i <= 2 ? 1.0 : -1.0);
            if (!ground.solid(cx, cz)) return false;
            for (Hazard h : hazards) if (h.covers(cx, cz)) return false;
        }
        return true;
    }

    /**
     * Whether a player at {@code px pz} has a clear cell within {@code ticks} of walking: where they stand, or the
     * nearest one a whole number of blocks off.
     */
    static boolean reachable(double px, double pz, int ticks, List<Hazard> hazards, Ground ground) {
        double budget = Math.min(FAR, ticks * WALK);
        int reach = (int) Math.floor(budget);
        for (int ring = 0; ring <= reach; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || dx * dx + dz * dz > budget * budget) continue;
                    if (clear(px + dx, pz + dz, hazards, ground)) return true;
                }
            }
        }
        return false;
    }

    // ---- the shapes strikes are made of ----

    /** A disc of radius {@code r} round {@code x z}. */
    static Hazard disc(double x, double z, double r) {
        return (px, pz) -> (px - x) * (px - x) + (pz - z) * (pz - z) <= r * r;
    }

    /** The band between radius {@code from} and {@code to} round {@code x z}. */
    static Hazard band(double x, double z, double from, double to) {
        return (px, pz) -> {
            double d = Math.hypot(px - x, pz - z);
            return d >= from && d <= to;
        };
    }

    /**
     * A disc of radius {@code r} round {@code x z} with a wedge left out: {@code half} degrees either side of the
     * bearing {@code away} (radians). No wedge when {@code half} is 0.
     */
    static Hazard sweep(double x, double z, double r, double away, double half) {
        return (px, pz) -> {
            double dx = px - x, dz = pz - z, d = Math.hypot(dx, dz);
            if (d > r) return false;
            if (d < 1.0E-3 || half <= 0.0) return true;
            double a = Math.toDegrees(Math.atan2(dz, dx) - away);
            a = ((a + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
            return Math.abs(a) > half;
        };
    }
}
