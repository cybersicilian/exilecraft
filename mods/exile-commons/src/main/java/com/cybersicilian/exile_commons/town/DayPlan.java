package com.cybersicilian.exile_commons.town;

import java.util.UUID;

/**
 * A townsperson's day, so the world shows the ledger: up at dawn, at their work site through the day, at the town's
 * square in the late afternoon (the market hour), about town in the evening, in bed at night. Each person keeps the
 * day a little off the bell ({@link #offset}) so a town doesn't move as one. No Minecraft types.
 */
public final class DayPlan {
    public enum Phase {
        WAKE, WORK, MARKET, EVENING, SLEEP
    }

    /** Most ticks a person runs early or late. */
    public static final int MAX_OFFSET = 600;

    private DayPlan() {
    }

    /** The phase at a time of day (ticks, 0 = sunrise, 12,000 = dusk), shifted by a person's offset. */
    public static Phase at(long dayTime, int offset) {
        long t = Math.floorMod(dayTime - offset, 24000L);
        if (t < 1000) return Phase.WAKE;
        if (t < 9000) return Phase.WORK;
        if (t < 11000) return Phase.MARKET;
        if (t < 12500) return Phase.EVENING;
        if (t < 23500) return Phase.SLEEP;
        return Phase.WAKE;
    }

    /** A person's own offset, from -MAX_OFFSET to MAX_OFFSET ticks. */
    public static int offset(UUID id) {
        return (int) Math.floorMod(id.getLeastSignificantBits() ^ (id.getMostSignificantBits() >>> 17), 2L * MAX_OFFSET + 1)
                - MAX_OFFSET;
    }

    /** How far from its anchor a person roams in each phase. */
    public static int roam(Phase phase) {
        return switch (phase) {
            case WORK -> 5;
            case MARKET -> 7;
            case SLEEP -> 1;
            case WAKE, EVENING -> 14;
        };
    }
}
