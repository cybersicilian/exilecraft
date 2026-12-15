package com.cybersicilian.exile.rules.crime;

/**
 * Highway Robbery's Legend of the Road, the peddlers' half (#1501, docs/progression/skills-niche-6.md § Highway
 * Robbery: "that region's caravans hand over without a fight, but ride with twice the escort"). Where the masked
 * thief was named, the roads are feared for a while, and who sets out there takes more company.
 */
public final class RoadRules {
    /** How far from the hold-up the road is feared, in blocks, and for how many days. */
    public static final double FEARED_REACH = 1024;
    public static final long FEARED_DAYS = 7;

    private RoadRules() {}

    /** Whether a road {@code blocks} from a hold-up named on day {@code named} is still feared on {@code today}. */
    public static boolean feared(long named, long today, double blocks) {
        return today >= named && today - named < FEARED_DAYS && blocks <= FEARED_REACH;
    }

    /**
     * How many walk with a traveller's lead: twice {@code others} on a feared road, and one rider for who would have
     * walked alone (twice none is none, and a feared road is not walked alone).
     */
    public static int escorted(int others, boolean feared) {
        int usual = Math.max(0, others);
        return feared ? Math.max(1, usual * 2) : usual;
    }
}
