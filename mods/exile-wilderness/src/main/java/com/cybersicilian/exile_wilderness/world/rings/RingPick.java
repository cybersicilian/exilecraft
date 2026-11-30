package com.cybersicilian.exile_wilderness.world.rings;

import java.util.List;

/**
 * Which ring a place counts as, for anything that varies by ring (structure loot: {@link InRing}). No Minecraft
 * types, so it is tested on its own.
 */
public final class RingPick {
    private RingPick() {
    }

    /**
     * The ring index a column counts as: past the last ring ({@link RingLayout#ringOf} returns the ring count there)
     * it counts as the last ring, since nothing beyond the border should roll better than the edge.
     */
    public static int clamp(int ring, int ringCount) {
        return Math.max(0, Math.min(ring, ringCount - 1));
    }

    /**
     * Whether a place in ring {@code ring} (a ring name, or null in a level without the ring layout) is one of
     * {@code rings}. Without a layout the answer is {@code whenNone}: the loot generator sets it on the innermost
     * ring's pools, so a world without rings rolls the earliest act.
     */
    public static boolean in(List<String> rings, String ring, boolean whenNone) {
        return ring == null ? whenNone : rings.contains(ring);
    }

    /** Whether a place in ring {@code ring} is at or beyond a creature's ring floor ({@link RingFloors}). */
    public static boolean atOrBeyond(int ring, int floor) {
        return ring >= floor;
    }
}
