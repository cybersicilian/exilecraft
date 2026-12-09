package com.cybersicilian.exile.rules.alchemy;

/**
 * When a keystone herb blooms (design doc 06-alchemy, "Keystone herbs"; #1310). Each of the seven herbs opens only at
 * its moment: sunwort at noon in full sun, nightlace at night, flickerroot blinking every few minutes, rainleaf while it
 * rains, frostspine the morning after a frost, gravebell under a full moon, cinderbloom by day beside lava, and the
 * eighth, stormbloom (docs/sky-life.md), under a thunderstorm high up. The block
 * reads the world into a {@link Sky}; this decides. Times are Minecraft day ticks: 0 is 06:00, 6000 noon, 18000
 * midnight.
 */
public final class KeystoneBloom {
    /** Noon in full sun: 10:30 to 13:30. */
    public static final long NOON_FROM = 4_500, NOON_TO = 7_500;
    /** Night: 19:00 to 05:00, when the moon is up and monsters walk. */
    public static final long NIGHT_FROM = 13_000, NIGHT_TO = 23_000;
    /** Morning: 05:00 to 09:00. */
    public static final long MORNING_FROM = 23_000, MORNING_TO = 3_000;
    /** Day for cinderbloom: sunrise to sunset on the Overworld clock, which the Nether keeps too. */
    public static final long DAY_TO = 12_000;
    /** Flickerroot opens for this long, then closes for as long: three minutes each way. */
    public static final long BLINK_TICKS = 3_600;
    /** A frost: open air at or below this, °C (ground frost forms a few degrees above freezing). */
    public static final double FROST_C = 4.0;

    /** The moments, one per keystone herb. */
    public enum Moment {
        NOON_SUN, NIGHT, BLINK, RAIN, FROST_MORNING, FULL_MOON, DAY_BY_LAVA,
        /** A thunderstorm over the plant high up: a storm over a minor island, or a Welkin thunderhead. */
        STORM_ALOFT;

        /** Only cinderbloom looks for lava, so only it pays for the search. */
        public boolean needsLava() { return this == DAY_BY_LAVA; }
    }

    /**
     * What the herb can tell about its spot: the day clock (0-23999), the game clock and a per-plant offset (blinking
     * plants keep their own rhythm), the moon phase (0 full), rain, whether the sky is open above it, the open-air
     * temperature in °C, whether lava is beside it, whether a thunderstorm stands over it and whether it stands
     * high up, where the sky crops grow (Exile Core's {@code SkyGround}).
     */
    public record Sky(long dayTime, long gameTime, long offset, int moonPhase, boolean raining, boolean openSky,
                      double celsius, boolean lavaNear, boolean thundering, boolean aloft) {
        /** A spot with no storm over it and grounded: the seven earth-bound herbs never ask more. */
        public Sky(long dayTime, long gameTime, long offset, int moonPhase, boolean raining, boolean openSky,
                   double celsius, boolean lavaNear) {
            this(dayTime, gameTime, offset, moonPhase, raining, openSky, celsius, lavaNear, false, false);
        }
    }

    private KeystoneBloom() {}

    /** True when {@code m}'s herb is open under {@code s}. */
    public static boolean blooms(Moment m, Sky s) {
        long t = Math.floorMod(s.dayTime(), 24_000L);
        return switch (m) {
            case NOON_SUN -> t >= NOON_FROM && t < NOON_TO && !s.raining() && s.openSky();
            case NIGHT -> night(t);
            case BLINK -> Math.floorMod(Math.floorDiv(s.gameTime() + s.offset(), BLINK_TICKS), 2L) == 0;
            case RAIN -> s.raining();
            case FROST_MORNING -> (t >= MORNING_FROM || t < MORNING_TO) && s.celsius() <= FROST_C;
            case FULL_MOON -> night(t) && Math.floorMod(s.moonPhase(), 8) == 0;
            case DAY_BY_LAVA -> t < DAY_TO && s.lavaNear();
            case STORM_ALOFT -> s.thundering() && s.aloft() && s.openSky();
        };
    }

    private static boolean night(long t) { return t >= NIGHT_FROM && t < NIGHT_TO; }
}
