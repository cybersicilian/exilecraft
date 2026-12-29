package com.cybersicilian.exile.rules.sky;

/** Tidal phase and occultation in sky coordinates. The two discs subtend their rendered angles. */
public final class CelestialEvents {
    private CelestialEvents() {}
    public static final int TIDE_PERIOD = 12000;
    public static double tide(long tick, int phase) {
        double range = .65 + .35 * Math.abs(Math.cos(Math.PI * phase / 4));
        return range * Math.cos(2 * Math.PI * Math.floorMod(tick, TIDE_PERIOD) / TIDE_PERIOD);
    }
    public enum Current { HIGH, EBB, LOW, FLOOD }
    public static Current current(long tick, int phase) {
        int t = Math.floorMod(tick, TIDE_PERIOD);
        if (t == 0)
            return Current.HIGH;
        if (t == TIDE_PERIOD / 2)
            return Current.LOW;
        return tide(t + 1, phase) > tide(t, phase) ? Current.FLOOD : Current.EBB;
    }

    public static final double SUN_RADIUS = Math.atan(.30);
    public static final double MOON_RADIUS = Math.atan(.20);
    /** Overlap area divided by the visible solar disc. Tangencies are clamped before acos. */
    public static double obscuredByOrbit(Sky.Moment moment) {
        return overlap(Math.cos(moment.moonLatitude()) * Math.cos(moment.moonElongation()));
    }
    public static double obscured(Dir sun, Dir moon) {
        if (sun.y() <= 0 || moon.y() <= 0)
            return 0;
        return overlap(sun.dot(moon));
    }
    private static double overlap(double dot) {
        double r = SUN_RADIUS, s = MOON_RADIUS;
        if (dot <= Math.cos(r + s))
            return 0;
        if (dot >= Math.cos(r - s))
            return s * s / (r * r);
        double d = Math.acos(dot);
        double a = Math.acos(Math.clamp((d * d + r * r - s * s) / (2 * d * r), -1., 1.));
        double b = Math.acos(Math.clamp((d * d + s * s - r * r) / (2 * d * s), -1., 1.));
        return (r * r * (a - Math.sin(2 * a) / 2) + s * s * (b - Math.sin(2 * b) / 2)) / (Math.PI * r * r);
    }
}
