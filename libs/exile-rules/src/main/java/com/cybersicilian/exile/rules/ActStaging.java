package com.cybersicilian.exile.rules;

/**
 * Act staging (#774; SevTech wave): the world opens up as the acts go by. The overworld's terrain fog starts close
 * and widens with each act, so early on the frontier is the next hill, not the horizon. It is a look, never a gate:
 * chunks still load and Distant Horizons still draws past it.
 *
 * <p>{@link #fogFraction} is the share of the player's own render distance at which fog closes in: Act 0 sees a bit
 * over half, each act adds about a tenth, and from Act 5 the fog sits where vanilla puts it.
 */
public final class ActStaging {
    private static final double[] FOG = {0.55, 0.62, 0.70, 0.79, 0.89, 1.0};

    private ActStaging() {}

    /** The fog's far edge as a share (0.55 to 1.0) of the render distance, for a player in {@code act}. */
    public static double fogFraction(int act) {
        return FOG[Math.max(0, Math.min(act, FOG.length - 1))];
    }
}
