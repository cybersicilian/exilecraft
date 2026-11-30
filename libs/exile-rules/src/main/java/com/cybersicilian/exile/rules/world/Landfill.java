package com.cybersicilian.exile.rules.world;

/** The fill rule of a landfill (design bible: Garbage needs a place to go): it takes what fits and refuses the rest. */
public final class Landfill {
    private Landfill() {}

    /** How many of {@code offered} items fit when {@code fill} of {@code capacity} is used. */
    public static int accept(int fill, int capacity, int offered) {
        return Math.max(0, Math.min(offered, capacity - fill));
    }

    /** A sink that takes tailings must be lined; an unlined one takes garbage only. */
    public static boolean takes(boolean lined, boolean tailings) { return lined || !tailings; }
}
