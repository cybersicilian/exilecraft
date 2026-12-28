package com.cybersicilian.exile.rules;

/** Below normal drying-room humidity. A fire still needs a source and a combustible target. */
public final class DryExposure {
    public static final double LIMIT = 0.15;
    private static final int KINDLING = 3;

    private DryExposure() {}

    public static boolean active(boolean enclosed, RoomClimate.Reading air) {
        return enclosed && air.humidity() < LIMIT;
    }

    /** Fuel reconditions between spells. A tick rollback cannot revive an old hazard. */
    public static long fuel(long previous, long now) {
        return DampExposure.consecutive(previous, now);
    }

    /** Double low odds, cap the bonus at 30 points and never override immunity. */
    public static int odds(int base, long sample, long now) {
        if (base <= 0 || !DampExposure.recent(sample, now) || DampExposure.minutes(sample) < KINDLING) return base;
        return base + Math.min(Math.min(base, 30), Integer.MAX_VALUE - base);
    }
}
