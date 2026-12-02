package com.cybersicilian.exile_wilderness.world.sky;

import java.util.function.IntPredicate;

/** The cloud deck's arithmetic (docs/welkin.md, "The cloud deck"), pure so the unit tests hold it without the game. */
public final class DeckRules {
    /** How far under the deck's underside ground is followed down. */
    static final int FOLLOW = 128;
    /** Open blocks a column may hold on the way (caves, overhangs) and still be ground, not something afloat. */
    static final int OPEN_ALLOWED = 16;

    private DeckRules() {
    }

    /** How closed the fog is at this height, eased at both ends: 0 at {@code open}, 1 at {@code closed}. */
    public static float closed(double y, double open, double closed) {
        double t = Math.clamp((y - open) / (closed - open), 0.0, 1.0);
        return (float) (t * t * (3 - 2 * t));
    }

    /** Where the fog ends: from {@code far} down to {@code near}, by equal ratios, so it closes evenly to the eye. */
    public static float fogEnd(float far, float near, float closed) {
        return far <= near ? far : (float) (far * Math.pow(near / far, closed));
    }

    /** Whether a column that reaches {@code base} is ground all the way down, rather than something floating. */
    public static boolean grounded(IntPredicate openAt, int base) {
        int open = 0;
        for (int y = base - 1; y >= base - FOLLOW; y--) {
            if (openAt.test(y) && ++open > OPEN_ALLOWED) {
                return false;
            }
        }
        return true;
    }
}
