package com.cybersicilian.exile.rules.command;

/**
 * Which way a piece planned from the post faces (docs/plans/command-post-rts.md, phase 1): quarter turns clockwise
 * from the block's own default, which is north for doors, gates, stairs and turrets. A piece planned along a dragged
 * line starts turned to sit across it, so a door or gate in a wall that runs north-south opens through the wall and
 * not along it; the plan table's turn peg turns it on from there. No Minecraft types.
 */
public final class Facing {
    /** Quarter turns in a full turn. */
    public static final int TURNS = 4;
    private static final String[] COMPASS = {"north", "east", "south", "west"};

    private Facing() {
    }

    /** {@code t} quarter turns brought into 0 to 3, so turning back past north comes round to west. */
    public static int turns(int t) {
        return Math.floorMod(t, TURNS);
    }

    /** The turn peg's next setting: a quarter turn more, and north again after west. */
    public static int next(int t) {
        return turns(t + 1);
    }

    /**
     * Quarter turns a north-facing piece takes to sit across a line dragged {@code dx} along x and {@code dz} along z:
     * none for a line along x (north already faces across it), one for a line along z. A click (no line) takes none.
     */
    public static int across(int dx, int dz) {
        return Math.abs(dz) > Math.abs(dx) ? 1 : 0;
    }

    /** The turns for a piece planned along a line ({@link #across}) with the turn peg at {@code peg}. */
    public static int along(int dx, int dz, int peg) {
        return turns(across(dx, dz) + peg);
    }

    /** The compass point a north-facing piece faces after {@code t} quarter turns: north, east, south or west. */
    public static String compass(int t) {
        return COMPASS[turns(t)];
    }
}
