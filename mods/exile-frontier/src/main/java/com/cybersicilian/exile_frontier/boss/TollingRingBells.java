package com.cybersicilian.exile_frontier.boss;

/**
 * Which of the Tolling Ring's bells break off, and when. Shared by the entity (which spawns that many loose bells)
 * and its model (which hides them), with no game classes so either side can read it.
 */
public final class TollingRingBells {
    /** Bells on the hoop. */
    public static final int COUNT = 8;
    /** The phases the fight can reach (three only in a Dissonant world). */
    public static final int PHASES = 3;
    /** How long the break-off animation shows a bell falling before it is hidden. */
    public static final float BREAK_SECONDS = 1.0F;
    /** Phase each bell breaks off in: alternate bells at two (four loose bells), two more at three (two). */
    private static final int[] BROKEN_AT = {2, 3, 2, Integer.MAX_VALUE, 2, 3, 2, Integer.MAX_VALUE};

    private TollingRingBells() {
    }

    /** The phase in which a bell breaks off the hoop, or {@code Integer.MAX_VALUE} if it never does. */
    public static int brokenAt(int bell) {
        return BROKEN_AT[bell];
    }

    /** How many bells break off on entering {@code phase}. */
    public static int breakingIn(int phase) {
        int n = 0;
        for (int at : BROKEN_AT) {
            n += at == phase ? 1 : 0;
        }
        return n;
    }
}
