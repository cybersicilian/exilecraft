package com.cybersicilian.exile_wilderness.geo;

/**
 * The thresholds RegionFeatures reads the world plan by. Lengths are blocks of ground (measured on the ball), heights
 * are blocks over the sea. The defaults keep to what the plan already says: a river's width is the drainage plan's own
 * (DrainageConfig.halfWidth), high ground starts about where fells do (RegionKind), and a harbour is a bay at harbour
 * scale (SeaShape's bay rule).
 *
 * @param fordWidth    the widest river, bank to bank, a ford crosses; a wider crossing is a bridge
 * @param riverReach   how far either side of a border a river still parts two regions: each step across the border is
 *                     read this far into both
 * @param alongShare   the share of a border's land steps that must cross a river for the river to part the regions
 * @param highGround   a border runs through high ground when even its lowest point stands this far over the sea...
 * @param saddle       ...and its highest point stands this much over its lowest, so it is a ridge with a pass in it
 * @param floodRise    floodplain: ground at most this far above the water of a river...
 * @param floodReach   ...and within this far of it
 * @param shelterReach how far a harbour's rays reach over the water
 * @param shelterHits  of sixteen bearings from the water off a shore, how many must meet land within reach (with the
 *                     open ones all together, one mouth) for it to be a sheltered harbour
 * @param marshPoints  the fewest marsh lattice points that make a marsh
 * @param plainPoints  the fewest low lattice points by a river that make a floodplain
 * @param scan         blocks between ground reads when a line is scanned for river ground
 */
public record FeatureTuning(int fordWidth, int riverReach, double alongShare, int highGround, int saddle, int floodRise,
                            int floodReach, int shelterReach, int shelterHits, int marshPoints, int plainPoints, int scan) {
    public static final FeatureTuning DEFAULT = new FeatureTuning(8, 64, 0.5, 40, 16, 4, 96, 160, 11, 3, 2, 2);

    public FeatureTuning {
        if (scan < 1 || fordWidth < 1 || riverReach < 0 || alongShare <= 0 || alongShare > 1) {
            throw new IllegalArgumentException("bad feature tuning");
        }
    }
}
