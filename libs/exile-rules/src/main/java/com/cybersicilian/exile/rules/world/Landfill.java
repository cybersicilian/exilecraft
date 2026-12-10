package com.cybersicilian.exile.rules.world;

/** The fill rule of a landfill (design bible: Garbage needs a place to go): it takes what fits and refuses the rest. */
public final class Landfill {
    private Landfill() {}

    /** How many of {@code offered} items fit when {@code fill} of {@code capacity} is used. */
    public static int accept(int fill, int capacity, int offered) {
        return Math.max(0, Math.min(offered, capacity - fill));
    }

    /**
     * How many of {@code offered} items a sink takes: all of them when it {@code unmakes} what it is fed (a Nullium
     * bin, #1077: it never fills), else what fits by {@link #accept(int, int, int)}.
     */
    public static int accept(int fill, int capacity, int offered, boolean unmakes) {
        return unmakes ? Math.max(0, offered) : accept(fill, capacity, offered);
    }

    /** A sink that takes tailings must be lined; an unlined one takes garbage only. */
    public static boolean takes(boolean lined, boolean tailings) { return lined || !tailings; }
}
