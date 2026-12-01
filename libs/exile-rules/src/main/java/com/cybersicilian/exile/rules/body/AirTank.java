package com.cybersicilian.exile.rules.body;

/**
 * A tank of breathing gas worn under water (#1299, the Deep's gear road): each second it gives back the breath the
 * water took, drowning and the Deep's squeeze alike, at {@link #TICKS_PER_MB} air ticks a millibucket, until it runs
 * dry. It spends whole millibuckets and never more than it holds or the breath bar needs.
 */
public final class AirTank {
    /**
     * Air ticks one millibucket gives back: a 1,000 mB tank is about four minutes of plain diving (20 ticks a second),
     * about a minute and a half at the Abyssal Chasm's floor in the dark (ten bands, twice over: 60 a second).
     */
    public static final int TICKS_PER_MB = 5;

    private AirTank() {}

    /** What one top-up spends ({@code mb}) and gives back ({@code air}, in air ticks). */
    public record TopUp(int mb, int air) {
        public static final TopUp NONE = new TopUp(0, 0);
    }

    /** The top-up for a breath bar at {@code air} of {@code maxAir} from a tank holding {@code held} mB. */
    public static TopUp topUp(int air, int maxAir, int held, int ticksPerMb) {
        int need = maxAir - air;
        if (need <= 0 || held <= 0 || ticksPerMb <= 0) return TopUp.NONE;
        int mb = Math.min(held, (need + ticksPerMb - 1) / ticksPerMb);
        return new TopUp(mb, Math.min(need, mb * ticksPerMb));
    }
}
