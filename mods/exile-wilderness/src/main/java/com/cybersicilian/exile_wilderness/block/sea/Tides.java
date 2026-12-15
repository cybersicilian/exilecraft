package com.cybersicilian.exile_wilderness.block.sea;

import net.minecraft.world.level.Level;

/**
 * The tide (calls dashboard csea-1, 2026-12-14): two a day, higher and lower at the full and the new moon, and felt
 * only where {@link TidewaterBlock} lies, on the Tidal Flats and round the tide pools. It is high at dawn and dusk and
 * low at noon and midnight. No sea water moves: the film over the flats rises and drains.
 */
public final class Tides {
    public static final int LOW = 0, MID = 1, HIGH = 2;
    /** A tide's length in ticks: two to the day. */
    public static final int PERIOD = 12000;

    private Tides() {
    }

    /** The water's height now, from -1 (lowest spring ebb) to 1 (highest spring flood). */
    public static double height(long dayTime, int moonPhase) {
        // Full (0) and new (4) moons pull hardest; the quarter moons (2, 6) leave a neap tide that never bares the flats.
        double range = 0.65 + 0.35 * Math.abs(Math.cos(Math.PI * moonPhase / 4.0));
        return Math.cos(2 * Math.PI * Math.floorMod(dayTime, (long) PERIOD) / PERIOD) * range;
    }

    /** {@link #LOW} (the flats lie bare), {@link #MID} or {@link #HIGH} (flooded). */
    public static int level(double height) {
        return height > 0.7 ? HIGH : height < -0.7 ? LOW : MID;
    }

    public static int level(Level level) {
        return level(height(level.getDayTime(), level.getMoonPhase()));
    }
}
