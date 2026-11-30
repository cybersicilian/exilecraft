package com.cybersicilian.exile.rules.weather;

/**
 * Thermals (idea 9, #876): hot ground (a lit campfire, a forge, lava) throws up a column of warm air that lifts a
 * glider flying over it. The lift fades with height above the heat and is gone past {@link #RANGE} blocks. Draft
 * numbers (rule 10). Paragliders has its own updrafts (its wind sources); this is for elytra-style wings.
 */
public final class Thermals {
    private Thermals() {}

    /** How high above the heat a thermal still lifts, in blocks. */
    public static final int RANGE = 24;
    /** Upward speed added per tick right over the heat, in blocks per tick. */
    public static final double MAX_LIFT = 0.06;

    /** The lift per tick at {@code height} blocks above the heat (1 is just over it); 0 out of range. */
    public static double lift(int height) {
        if (height < 1 || height > RANGE) return 0;
        return MAX_LIFT * (1.0 - (height - 1) / (double) RANGE);
    }
}
