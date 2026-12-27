package com.cybersicilian.exile_wilderness.block.hold;

/** Stateless decision shared by frame growth and its boundary checks. */
public final class HoldGrowth {
    private HoldGrowth() {}

    /** A living shell can occupy only an intact, submerged frame next to submerged living shell. */
    public static boolean canGrow(boolean frame, boolean submerged, boolean livingNeighbour) {
        return frame && submerged && livingNeighbour;
    }
}
