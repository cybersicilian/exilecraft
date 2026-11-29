package com.cybersicilian.exile_commons.town;

/**
 * A townsperson's five needs, each 0 to 100, and the mood they add up to (Eco style).
 */
public final class Needs {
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

    public double mood() {
        return clamp(food * W_FOOD + home * W_HOME + work * W_WORK + safety * W_SAFETY + community * W_COMMUNITY
                + modifier);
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
