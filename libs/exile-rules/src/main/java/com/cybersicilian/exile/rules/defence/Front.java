package com.cybersicilian.exile.rules.defence;

/**
 * One stretch of a town's edge as raiders read it (docs/invasions-and-defense.md, the weak points): the first thing a
 * walker coming in on one bearing from the muster can't step over, read by {@link EdgeWalk} (in the world, by Legends'
 * {@code WallSurvey}). No Minecraft types.
 *
 * @param wall    how high the barrier stands above the ground the walker stood on, in blocks (a fence counts 1.5); 0
 *                when nothing stops a walker on this bearing
 * @param hard    every block of it is too tough for a breacher (stone holds; planks, doors and glass don't)
 * @param lip     its outer face has an overhang at the top, which a climber can't get past
 * @param footing blocks under it a sapper can't dig through (stone-brick tough, or water or lava), counted up to
 *                {@link #DEEP}
 * @param guns    turrets whose reach covers it
 * @param heard   a listening drum hears digging under it (#1946): a sapper there is met before it is through
 * @param traps   traps (barbed wire, mines) a walker crosses on its way in to the barrier: the killing ground (#1912)
 */
public record Front(double wall, boolean hard, boolean lip, int footing, int guns, boolean heard, int traps) {
    /** A barrier at least this high stops a walker: one block is a step, a fence (1.5) is not. */
    public static final double BARRIER = 1.5;
    /** Footing this deep stops a sapper (docs: three blocks of foundation). */
    public static final int DEEP = 3;
    /** Nothing stands on this bearing and no gun covers it. */
    public static final Front OPEN = new Front(0, false, false, 0, 0);

    public Front {
        if (wall < 0 || footing < 0 || guns < 0 || traps < 0) throw new IllegalArgumentException("a front reads no negative numbers");
        footing = Math.min(footing, DEEP);
    }

    /** A stretch no drum hears, with no traps before it. */
    public Front(double wall, boolean hard, boolean lip, int footing, int guns) {
        this(wall, hard, lip, footing, guns, false, 0);
    }

    /** A stretch with no traps before it. */
    public Front(double wall, boolean hard, boolean lip, int footing, int guns, boolean heard) {
        this(wall, hard, lip, footing, guns, heard, 0);
    }

    /** Whether anything on this bearing stops a walker. */
    public boolean walled() {
        return wall >= BARRIER;
    }

    /** The same stretch with {@code n} turrets covering it. */
    public Front withGuns(int n) {
        return new Front(wall, hard, lip, footing, n, heard, traps);
    }

    /** Whether a sapper is answered here: footing too deep to dig, or a listening drum that hears it (docs: either). */
    public boolean sapperAnswered() {
        return footing >= DEEP || heard;
    }
}
