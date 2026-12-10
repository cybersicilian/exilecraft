package com.cybersicilian.exile.rules.weather;

/**
 * Dawn mist (#1784): low ground holds mist from first light until the sun has climbed, where the air is humid and
 * cool. It gathers in the hollows, so the same dawn is clear on the hill above. Draft numbers (rule 10).
 */
public final class DawnMist {
    private DawnMist() {}

    /** Sun altitudes, degrees: mist gathers between the first two, thins between the last two. */
    public static final double GATHERS = -10, THICK = -2, THINS = 5, GONE = 16;
    /** How far the mist's top fades out above it, in blocks. */
    public static final double TOP_FADE = 5;

    /**
     * How thick the mist lies, 0 to 1.
     *
     * @param sinSun   sine of the sun's altitude over the place
     * @param morning  the sun is before its noon
     * @param downfall the biome's downfall, 0 (dry) to 1
     * @param celsius  the outdoor temperature
     * @param wet      0 to 1, how lately it rained: wet ground makes drier country misty for a while
     * @param lowness  blocks the ground lies below the land around it
     */
    public static double strength(double sinSun, boolean morning, double downfall, double celsius, double wet, double lowness) {
        if (!morning) return 0;
        double altitude = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, sinSun))));
        double dawn = ramp(altitude, GATHERS, THICK) * (1 - ramp(altitude, THINS, GONE));
        double humid = ramp(downfall + 0.3 * wet, 0.35, 0.8);
        double cool = ramp(celsius, -10, 0) * (1 - ramp(celsius, 14, 24));
        return dawn * humid * cool * ramp(lowness, 1.5, 8);
    }

    /** How much of the mist is round an eye at {@code y}, with the mist's top at {@code top}. */
    public static double at(double y, double top) {
        return 1 - ramp(y, top, top + TOP_FADE);
    }

    static double ramp(double v, double from, double to) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }
}
