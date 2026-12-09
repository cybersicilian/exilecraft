package com.hbm.ntm.cycle;

/**
 * A waste drum's rules (upstream {@code WasteDrum}, {@code TileEntityWasteDrum}; plan § 2, keep row 6). Waste brings
 * decay heat that halves on its own; while it is hot the drum needs water beside it (a cooling pond: upstream cooled
 * drums by the water blocks around them), one open water face per {@value #COOL_PER_FACE} units of heat. A drum short
 * of water boils dry, and after {@value #BOIL_DRY} seconds dry it spills its waste into the land. Pure Java.
 */
public final class DrumRules {
    /** Waste one drum holds. */
    public static final int CAPACITY = 16;
    /** Decay heat one fresh waste brings. */
    public static final double HEAT_PER_WASTE = 1.0;
    /** Ticks for decay heat to halve: 20 in-game days (a year is 168, docs/calendar.md). */
    public static final long HALF_LIFE = 20L * 24_000L;
    /** Heat one water face carries away. */
    public static final double COOL_PER_FACE = 4.0;
    /** Below this a drum is cool enough to stand dry. */
    public static final double SAFE = 0.5;
    /** Seconds short of water before it spills. */
    public static final int BOIL_DRY = 300;
    /** Seconds of a dry count a wetted drum sheds each second. */
    public static final int RECOVER = 10;
    /** Land contamination (SPILL) per waste spilled; an RBMK meltdown writes 60 plus 25 a rod at its centre. */
    public static final double SPILL_PER_WASTE = 3.0;

    private DrumRules() {}

    /** Decay heat {@code heat} after {@code ticks}. */
    public static double decayed(double heat, long ticks) {
        return ticks <= 0 ? heat : heat * Math.pow(0.5, (double) ticks / HALF_LIFE);
    }

    /** Water faces a drum at {@code heat} needs. */
    public static int waterNeeded(double heat) {
        return heat <= SAFE ? 0 : (int) Math.ceil(heat / COOL_PER_FACE);
    }

    /** The dry count after one second with {@code faces} of water against {@code needed}. */
    public static int dryAfter(int dry, int faces, int needed) {
        return faces < needed ? dry + 1 : Math.max(0, dry - RECOVER);
    }
}
