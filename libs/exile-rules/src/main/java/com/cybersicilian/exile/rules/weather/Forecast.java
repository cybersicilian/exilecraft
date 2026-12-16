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

    /** What the sky over a spot does next. */
    public enum Change { NONE, RAIN, STORM, CLEARING }

    /**
     * The sky over one spot: what falls now, what comes next and in how many ticks. {@code next} is {@link Change#NONE}
     * when nothing is on its way.
     */
    public record Outlook(boolean raining, boolean thundering, Change next, long inTicks) {
        public static final Outlook SETTLED = new Outlook(false, false, Change.NONE, 0);

        private boolean changedBy(long ahead) { return next != Change.NONE && inTicks <= ahead; }

        /** Whether rain or snow falls {@code ahead} ticks from now. */
        public boolean rainingIn(long ahead) { return changedBy(ahead) ? next != Change.CLEARING : raining; }

        /** Whether a thunderstorm is overhead {@code ahead} ticks from now. */
        public boolean thunderingIn(long ahead) { return changedBy(ahead) ? next == Change.STORM : thundering; }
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

    /** Ticks until the storm's far edge leaves (px, pz) on its present course, or -1 when it isn't over it or stands still. */
    public static long departure(Storm s, double px, double pz) {
        double dx = s.x() - px, dz = s.z() - pz, r = s.radius();
        double c = dx * dx + dz * dz - r * r;
        double a = s.vx() * s.vx() + s.vz() * s.vz();
        if (c > 0 || a == 0) return -1;
        double b = 2 * (dx * s.vx() + dz * s.vz());
        return (long) Math.ceil((-b + Math.sqrt(b * b - 4 * a * c)) / (2 * a));
    }

    /**
     * The sky over (px, pz) read from the storms that carry rain: under one, when the last of them has gone (or a
     * thunderstorm comes first); under clear sky, the first to arrive. Whiteouts are not rain.
     */
    public static Outlook outlook(Collection<Storm> storms, double px, double pz) {
        boolean raining = false, thundering = false, stays = false;
        long clears = 0, comes = Long.MAX_VALUE, storm = Long.MAX_VALUE;
        Change arriving = Change.NONE;
        for (Storm s : storms) {
            if (!s.precipitating() || s.kind().whiteout()) continue;
            if (s.covers(px, pz)) {
                raining = true;
                thundering |= s.kind().soaks();
                long gone = departure(s, px, pz);
                if (gone < 0) stays = true;
                else clears = Math.max(clears, gone);
                continue;
            }
            long eta = arrival(s, px, pz);
            if (eta < 0) continue;
            if (s.kind().soaks()) storm = Math.min(storm, eta);
            if (eta < comes) {
                comes = eta;
                arriving = s.kind().soaks() ? Change.STORM : Change.RAIN;
            }
        }
        if (!raining) return arriving == Change.NONE ? Outlook.SETTLED : new Outlook(false, false, arriving, comes);
        if (!thundering && storm != Long.MAX_VALUE && (stays || storm <= clears)) return new Outlook(true, false, Change.STORM, storm);
        return stays ? new Outlook(true, thundering, Change.NONE, 0) : new Outlook(true, thundering, Change.CLEARING, clears);
    }

    /** The compass point of (tx, tz) seen from (px, pz). */
    public static Bearing bearing(double px, double pz, double tx, double tz) {
        double deg = Math.toDegrees(Math.atan2(tx - px, -(tz - pz)));
        int i = (int) Math.floorMod(Math.round(deg / 45.0), 8);
        return Bearing.values()[i];
    }
}
