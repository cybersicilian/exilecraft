package com.cybersicilian.exile.rules.body;

/**
 * Body temperature (docs/body-temperature.md): one need that runs from chilled to overheated. The air where you stand
 * (the room climate's reading: biome, altitude, season, room, warm springs) is what you feel, moved by what you wear,
 * a fire beside you, something warm or cool inside you and being wet. Past the comfortable band the body drifts toward
 * a strain of -1 (freezing) to +1 (heatstroke); back inside it, toward 0. The band is wide on purpose (Ian, 2026-12-04:
 * winter cold for players stays with storms): a temperate winter or a desert noon in the shade asks nothing, a snow
 * field in winter, a high peak, the Nether or a forge room does. Draft numbers (rule 10).
 */
public final class BodyHeat {
    private BodyHeat() {}

    /** Felt air colder than this begins to chill: a temperate winter (about -4 °C) does not, a snowy winter does. */
    public static final double COLD_BELOW_C = -10.0;
    /** Felt air hotter than this begins to overheat: a desert (40 °C, the cap) does bare and does more dressed. */
    public static final double HOT_ABOVE_C = 34.0;
    /** Degrees past the band at which the strain's target is full. */
    public static final double SPAN_C = 20.0;
    /** What each worn layer (an armour slot or a clothes place) keeps out of the cold. */
    public static final double LAYER_WARMTH_C = 3.0;
    /** What each worn layer adds to the heat. */
    public static final double LAYER_HEAT_C = 1.5;
    /** A lit fire, furnace or forge within three blocks. */
    public static final double FIRE_C = 20.0;
    /** A warm dish or drink inside you (Warm Belly, hot tea, cocoa). */
    public static final double WARM_INSIDE_C = 10.0;
    /** A cool drink inside you. */
    public static final double COOL_INSIDE_C = 10.0;
    /** Wet through (swimming, rain), and for a while after. */
    public static final double WET_C = 8.0;
    /** Share of the way to its target the body moves each step (a step is two seconds). */
    public static final double DRIFT = 0.05;
    /** The faster drift beside a fire: you thaw quickly at a hearth. */
    public static final double FIRE_DRIFT = 0.15;
    /** Strain past which the tells show (frost at the screen's edge, sweat). */
    public static final double TELL = 0.3;
    /** Strain past which heat slows you (heatstroke). */
    public static final double STROKE = 0.6;
    /** Strain at which it harms: fully frozen, or heatstroke's damage. */
    public static final double HARM = 0.9;

    /**
     * What one step reads. {@code coldLands} and {@code heatLands} are the shares of cold and heat that get through
     * worn resistances (1 bare, less with cold or fire pips).
     */
    public record Inputs(double airC, int layers, boolean fire, boolean warmInside, boolean coolInside, boolean wet,
                         double coldLands, double heatLands) {}

    /** What the cold side feels: layers count fully against the cold. */
    public static double coldFeel(Inputs in) { return in.airC() + in.layers() * LAYER_WARMTH_C + common(in); }

    /** What the hot side feels: layers add a little heat. */
    public static double hotFeel(Inputs in) { return in.airC() + in.layers() * LAYER_HEAT_C + common(in); }

    private static double common(Inputs in) {
        return (in.fire() ? FIRE_C : 0) + (in.warmInside() ? WARM_INSIDE_C : 0) - (in.coolInside() ? COOL_INSIDE_C : 0)
                - (in.wet() ? WET_C : 0);
    }

    /** The strain the body drifts toward: negative in the cold, positive in the heat, 0 inside the band. */
    public static double target(Inputs in) {
        double cold = coldFeel(in);
        if (cold < COLD_BELOW_C) return -Math.min(1.0, (COLD_BELOW_C - cold) / SPAN_C) * clamp01(in.coldLands());
        double hot = hotFeel(in);
        if (hot > HOT_ABOVE_C) return Math.min(1.0, (hot - HOT_ABOVE_C) / SPAN_C) * clamp01(in.heatLands());
        return 0.0;
    }

    /** The body after one step from {@code strain}. */
    public static double step(double strain, Inputs in) {
        double next = strain + (target(in) - strain) * (in.fire() ? FIRE_DRIFT : DRIFT);
        return Math.abs(next) < 1e-3 ? 0.0 : Math.max(-1.0, Math.min(1.0, next));
    }

    /** How far frost has crept in, 0 to 1: none until the tell, full (vanilla's freezing harm) at {@link #HARM}. */
    public static double frost(double strain) { return clamp01((-strain - TELL) / (HARM - TELL)); }

    /** Sweating: the hot tell, with a little more hunger. */
    public static boolean sweating(double strain) { return strain >= TELL; }

    /** Heatstroke: slow and weak. */
    public static boolean stroke(double strain) { return strain >= STROKE; }

    /** Heatstroke that harms. */
    public static boolean harmedByHeat(double strain) { return strain >= HARM; }

    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
}
