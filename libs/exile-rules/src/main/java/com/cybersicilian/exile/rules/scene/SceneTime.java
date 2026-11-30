package com.cybersicilian.exile.rules.scene;

/**
 * Time in scenes. A scene is timed in game ticks (20 a second), or in beats of its music so cuts and hits land on
 * the beat ({@code docs/score-and-scenes.md}, "Cueing"); beats become ticks once, when the scene is read.
 */
public final class SceneTime {
    public static final double TICKS_PER_SECOND = 20.0;

    private SceneTime() {}

    /** Ticks in {@code beats} at {@code bpm}. */
    public static double beatsToTicks(double beats, double bpm) {
        if (bpm <= 0) throw new IllegalArgumentException("bpm must be positive: " + bpm);
        return beats * 60.0 / bpm * TICKS_PER_SECOND;
    }

    /**
     * How far the letterbox bars are in (0 to 1) at {@code t} of a scene {@code length} ticks long: they slide in over
     * {@code in} ticks and out over the last {@code out}, eased.
     */
    public static double letterbox(double t, double length, double in, double out) {
        if (t < 0 || t > length) return 0.0;
        double a = in <= 0 ? 1.0 : Math.min(1.0, t / in);
        double b = out <= 0 ? 1.0 : Math.min(1.0, (length - t) / out);
        double f = Math.min(a, b);
        return f * f * (3 - 2 * f);
    }
}
