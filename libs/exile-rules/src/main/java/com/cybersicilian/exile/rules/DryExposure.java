package com.cybersicilian.exile.rules;

/** Dry fuel still needs an ignition source. These bonuses apply only to existing positive fire ratings. */
public final class DryExposure {
    public static final double LIMIT = 0.15;

    /** Extra half-ratings, capped in points. The first two samples of a normal drying spell carry no bonus. */
    public enum Risk {
        PARCHED(3, 2, 30), HOT_DRY(3, 1, 15), HOT_PARCHED(2, 4, 60), NONE(0, 0, 0);

        private final int samples, halves, cap;

        Risk(int samples, int halves, int cap) {
            this.samples = samples;
            this.halves = halves;
            this.cap = cap;
        }

        int odds(int base, int count) {
            if (base <= 0 || count < samples) return base;
            int bonus = Math.min(cap, Math.min(base, 30) * halves / 2);
            return base + Math.min(bonus, Integer.MAX_VALUE - base);
        }
    }

    private DryExposure() {}

    public static boolean active(boolean enclosed, RoomClimate.Reading air) {
        return enclosed && air.humidity() < LIMIT;
    }

    // Fuel is transient. Keep its last tick in the standard position and split the low byte
    // between consecutive exposure (six bits) and the current risk (two bits).
    private static final int COUNT = 63;
    private static final Risk[] RISKS = Risk.values();

    public static long fuel(long previous, long now) { return fuel(previous, now, Risk.PARCHED); }

    public static long fuel(long previous, long now, Risk risk) {
        if (risk == Risk.NONE) return 0;
        long raw = previous & ~0xc0L;
        long next = DampExposure.consecutive(raw, now);
        int count = Math.min(COUNT, DampExposure.minutes(next));
        // A shared wall takes the stronger exposure, without adding a second minute.
        if (next == raw && RISKS[band(previous)].halves >= risk.halves) return previous;
        return (next & ~255L) | (risk.ordinal() << 6) | count;
    }

    private static int band(long sample) { return (int) (sample >>> 6) & 3; }

    public static int odds(int base, long sample, long now) {
        if (!DampExposure.recent(sample, now)) return base;
        return RISKS[band(sample)].odds(base, (int) sample & COUNT);
    }
}
