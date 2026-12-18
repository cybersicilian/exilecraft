package com.cybersicilian.exile_wilderness.world.sea;

/**
 * Who crosses the seam between the overworld's sea and the Fathom (docs/fathom.md, "The seam"), pure so the unit tests
 * hold it without the game; {@link SeaCrossing} carries it out.
 */
public final class Seam {
    /** How open a column must be to cross down: a little over none, so the abyss's edge doesn't flicker. */
    public static final double OPEN_ENOUGH = 0.05;

    public enum Move { STAY, DOWN, UP }

    private Seam() {
    }

    /**
     * What something at height y should do. {@code share} is how open its column is to the abyss (0 closed, 1 open).
     * Down: in the overworld's water, over the abyss, under {@link Fathom#CROSS_DOWN}. Up: at {@link Fathom#CROSS_UP}
     * in the Fathom, or sideways out of the abyss inside the band, where the sea over a closed column is the
     * overworld's (the Fathom's rock under land begins a little way on).
     */
    public static Move move(boolean inFathom, double y, boolean inWater, double share) {
        if (!inFathom) {
            return y < Fathom.CROSS_DOWN && inWater && share > OPEN_ENOUGH ? Move.DOWN : Move.STAY;
        }
        return y >= Fathom.CROSS_UP || (y >= Fathom.BAND_BLEND && share <= 0) ? Move.UP : Move.STAY;
    }
}
