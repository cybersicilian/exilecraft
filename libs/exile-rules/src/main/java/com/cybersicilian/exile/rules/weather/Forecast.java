package com.cybersicilian.exile.rules.weather;

import java.util.Collection;
import java.util.Optional;

/**
 * Reading the weather ahead (the Weatherwise feat, "feel a storm coming a day ahead", and the Fisher background): of
 * the storms the engine is tracking, the worst one whose path will carry it over you within the horizon, where it is
 * now and how long until it arrives. Storms move in straight lines between engine updates, so the answer is the
 * first time the moving circle reaches you; a storm already over you is no news.
 */
public final class Forecast {
    /** One game day, the feat's horizon. */
    public static final long DAY = 24_000;

    /** Eight compass points. North is -z and east is +x, as in Minecraft. */
    public enum Bearing { NORTH, NORTHEAST, EAST, SOUTHEAST, SOUTH, SOUTHWEST, WEST, NORTHWEST }

    /** How soon, in words a player reads: within the hour, before long (a quarter day), or today. */
    public enum When { WITHIN_THE_HOUR, BEFORE_LONG, TODAY }

    /** A storm on its way: which, from where, and in how many ticks it arrives. */
    public record Warning(Storm storm, Bearing from, long etaTicks) {
        public When when() {
            if (etaTicks < 1_000) return When.WITHIN_THE_HOUR;
            if (etaTicks < DAY / 4) return When.BEFORE_LONG;
            return When.TODAY;
        }
    }

    private Forecast() {}

    /**
     * The warning worth giving at (px, pz): the most severe storm that arrives within {@code horizon} ticks, the
     * sooner of two equally severe. Plain rain is never worth a warning.
     */
    public static Optional<Warning> next(Collection<Storm> storms, double px, double pz, long horizon) {
        Warning best = null;
        for (Storm s : storms) {
            if (s.kind() == Storm.Kind.RAIN || s.covers(px, pz)) continue;
            long eta = arrival(s, px, pz);
            if (eta < 0 || eta > horizon) continue;
            Warning w = new Warning(s, bearing(px, pz, s.x(), s.z()), eta);
            if (best == null || s.severity() > best.storm().severity()
                    || (s.severity() == best.storm().severity() && eta < best.etaTicks())) best = w;
        }
        return Optional.ofNullable(best);
    }

    /**
     * Ticks until the storm's edge first reaches (px, pz) on its present course, 0 when it already covers it, or -1
     * when its course misses.
     */
    public static long arrival(Storm s, double px, double pz) {
        double dx = s.x() - px, dz = s.z() - pz, r = s.radius();
        double c = dx * dx + dz * dz - r * r;
        if (c <= 0) return 0;
        double a = s.vx() * s.vx() + s.vz() * s.vz();
        if (a == 0) return -1;
        double b = 2 * (dx * s.vx() + dz * s.vz());
        double disc = b * b - 4 * a * c;
        if (disc < 0) return -1;
        double t = (-b - Math.sqrt(disc)) / (2 * a);
        return t < 0 ? -1 : (long) Math.ceil(t);
    }

    /** The compass point of (tx, tz) seen from (px, pz). */
    public static Bearing bearing(double px, double pz, double tx, double tz) {
        double deg = Math.toDegrees(Math.atan2(tx - px, -(tz - pz)));
        int i = (int) Math.floorMod(Math.round(deg / 45.0), 8);
        return Bearing.values()[i];
    }
}
