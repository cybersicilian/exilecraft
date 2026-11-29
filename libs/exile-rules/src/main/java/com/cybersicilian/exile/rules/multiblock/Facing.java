package com.cybersicilian.exile.rules.multiblock;

/**
 * Which way a structure's front faces. A pattern is written with its front to the south; rotation {@code r} turns it
 * {@code r} quarter turns clockwise (seen from above), so its front faces {@code Facing.values()[r]}.
 */
public enum Facing {
    SOUTH, WEST, NORTH, EAST;

    /** The rotation (quarter turns clockwise from the pattern as written) that makes the front face this way. */
    public int rotation() { return ordinal(); }

    public static Facing ofRotation(int quarterTurns) { return values()[Math.floorMod(quarterTurns, 4)]; }
}
