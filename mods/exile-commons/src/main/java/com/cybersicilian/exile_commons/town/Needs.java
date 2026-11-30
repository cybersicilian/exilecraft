package com.cybersicilian.exile_commons.town;

import java.util.function.Function;

/**
 * A townsperson's five needs, each 0 to 100, and the mood they add up to (Eco style). A specialist's definition may
 * weigh the needs differently ({@link Weights}): a Wayfinder minds safety, a Peddler the market.
 */
public final class Needs {
    /**
     * How much each need counts toward mood, as a multiplier on the base weights (1 = as everyone). The weights are
     * normalised, so mood stays on the same 0 to 100 scale: a weight of 2 on safety makes safety count for more and
     * the others for less.
     */
    public record Weights(double food, double home, double work, double safety, double community) {
        public static final Weights EVEN = new Weights(1, 1, 1, 1, 1);
    }

    /** A specialist id (or null for common folk) to its weights; Commons' resident definitions set it on reload. */
    public static volatile Function<String, Weights> weightsOf = id -> Weights.EVEN;

    public static final double W_FOOD = 0.30;
    public static final double W_HOME = 0.20;
    public static final double W_WORK = 0.20;
    public static final double W_SAFETY = 0.15;
    public static final double W_COMMUNITY = 0.15;

    public double food = 50;
    public double home = 50;
    public double work = 50;
    public double safety = 50;
    public double community = 50;
    /** Offset from {@link MoodModifiers}, set each daily step (other mods' traits, memories and the like). */
    public double modifier;
    /** This person's weights, from their specialist definition; refreshed each daily step. Not saved. */
    public Weights weights = Weights.EVEN;

    public double mood() {
        Weights m = weights;
        double wf = W_FOOD * m.food(), wh = W_HOME * m.home(), ww = W_WORK * m.work(), ws = W_SAFETY * m.safety(),
                wc = W_COMMUNITY * m.community(), sum = wf + wh + ww + ws + wc;
        if (sum <= 0) return clamp(modifier + 50);
        return clamp((food * wf + home * wh + work * ww + safety * ws + community * wc) / sum + modifier);
    }

    /** The lowest need's name, for the Ledger's "what's dragging it down". */
    public String worst() {
        String name = "food";
        double v = food;
        if (home < v) { name = "home"; v = home; }
        if (work < v) { name = "work"; v = work; }
        if (safety < v) { name = "safety"; v = safety; }
        if (community < v) { name = "community"; }
        return name;
    }

    public static double clamp(double v) {
        return Math.max(0, Math.min(100, v));
    }
}
