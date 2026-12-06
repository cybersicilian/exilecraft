package com.cybersicilian.exile.rules.weather;

/**
 * A rainbow after rain (#1784): a bow {@link #RADIUS} degrees round the point opposite the sun, so it stands only
 * while the sun is up and lower than that, and it is taller the lower the sun.
 */
public final class Rainbow {
    private Rainbow() {}

    /** The bow's radius round the antisolar point and its width, degrees. */
    public static final double RADIUS = 42, WIDTH = 2.4;
    /** Seconds after the rain ends: the bow comes in, holds, and is gone. */
    public static final double COMES = 8, HOLDS = 180, GONE = 270;

    /** How bright the bow stands, 0 to 1: {@code seconds} since the rain ended, the sun {@code sinSun} high. */
    public static double strength(double seconds, double sinSun) {
        if (seconds < 0) return 0;
        double altitude = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, sinSun))));
        double up = DawnMist.ramp(altitude, 0, 4) * (1 - DawnMist.ramp(altitude, RADIUS - 6, RADIUS));
        return up * DawnMist.ramp(seconds, 0, COMES) * (1 - DawnMist.ramp(seconds, HOLDS, GONE));
    }
}
