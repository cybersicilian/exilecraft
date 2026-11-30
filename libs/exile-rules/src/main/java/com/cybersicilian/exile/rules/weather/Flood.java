package com.cybersicilian.exile.rules.weather;

/**
 * Flash floods: a heavy storm that sits over a river or swamp long enough raises its water, a block per
 * {@link Config#soakTicksPerRise} of downpour, up to {@link Config#maxRise}. The water spreads out of its banks along
 * the ground, at most {@link Config#maxBlocks} new source blocks per flooded area, and stays until the storm has been
 * gone {@link Config#recedeTicks}; then every block the flood placed drains away, so a flood never leaves new water in
 * a finite world. Soaking builds while heavy rain falls and drains, slower, while it doesn't.
 *
 * @see Storm#soaking()
 */
public final class Flood {
    /**
     * @param cellSize         blocks on a side of one flood area (a river reach)
     * @param soakTicksPerRise ticks of heavy rain over an area for each block the water rises
     * @param maxRise          blocks the water rises at most
     * @param maxBlocks        source blocks one area's flood places at most
     * @param recedeTicks      ticks after the last heavy rain before the water goes down
     * @param dryRate          soak lost per tick without heavy rain, as a fraction of a tick gained
     */
    public record Config(int cellSize, int soakTicksPerRise, int maxRise, int maxBlocks, int recedeTicks, double dryRate) {
        public static final Config DEFAULT = new Config(48, 2_400, 2, 1_500, 3_000, 0.25);
    }

    private Flood() {}

    /** Soak after {@code ticks} more ticks, with or without heavy rain falling; never below zero. */
    public static double soak(Config c, double soak, long ticks, boolean pouring) {
        return pouring ? soak + ticks : Math.max(0, soak - ticks * c.dryRate());
    }

    /** Blocks the water stands above its normal level at this soak, 0 to {@link Config#maxRise}. */
    public static int rise(Config c, double soak) {
        return (int) Math.min(c.maxRise(), Math.floor(soak / c.soakTicksPerRise()));
    }

    /** Whether a flood whose area last saw heavy rain at {@code lastPour} drains at {@code now}. */
    public static boolean recedes(Config c, long now, long lastPour) {
        return now - lastPour >= c.recedeTicks();
    }
}
