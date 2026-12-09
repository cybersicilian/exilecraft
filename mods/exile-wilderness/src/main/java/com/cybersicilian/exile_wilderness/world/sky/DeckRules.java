package com.cybersicilian.exile_wilderness.world.sky;

import java.util.function.IntPredicate;

/**
 * The cloud layer's arithmetic (docs/welkin.md, "The cloud layer"), pure so the unit tests hold it without the game.
 *
 * <p>Inside the cloud you see {@link #IN_CLOUD} blocks, not a whiteout. Each world stops somewhere in the cloud (the
 * overworld at {@link Welkin#OVERWORLD_TOP}, the Welkin at its {@link Welkin#FLOOR}), so wherever no sheet of cloud
 * stands between the eye and that edge, the fog ends {@link #SPARE} blocks short of it.
 */
public final class DeckRules {
    /** How far under the layer's underside ground is followed down. */
    static final int FOLLOW = 128;
    /** Open blocks a column may hold on the way (caves, overhangs) and still be ground, not something afloat. */
    static final int OPEN_ALLOWED = 16;
    /** How far you see inside the cloud, in blocks: where the fog ends there. */
    public static final float IN_CLOUD = 18f;
    /** Blocks the fog's end keeps short of where a world stops. */
    static final float SPARE = 2f;
    /** The nearest the fog ever closes in, in blocks. */
    public static final float NEAREST = 4f;
    /** Blocks over which the layer's underside fades out under a rising eye, and the sea fades in over it. */
    public static final int FADE = 6;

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

    /** How deep in the cloud an eye is: 0 in open air, 1 inside. The fog's colour follows it. */
    public static float depth(boolean welkin, double eye) {
        return welkin ? closed(eye, Welkin.FOG_ABOVE, Welkin.SEA_TOP) : closed(eye, Welkin.FOG_BELOW, Welkin.DECK_BASE);
    }

    /** How much of the layer's underside an eye in the overworld sees: all of it below, none once inside the cloud. */
    public static float undersideShown(double eye) {
        return 1 - closed(eye, Welkin.DECK_BASE - FADE, Welkin.DECK_BASE);
    }

    /** How much of the cloud sea an eye in the Welkin sees: none inside the cloud, all of it once above. */
    public static float seaShown(double eye) {
        return closed(eye, Welkin.SEA_TOP, Welkin.SEA_TOP + FADE);
    }

    /**
     * Where the fog ends for an eye at this height, {@code far} being where it ends in open air: it closes to
     * {@link #IN_CLOUD} inside the cloud, and, as far as no sheet of cloud hides it, short of where the world stops.
     */
    public static float fog(boolean welkin, double eye, float far) {
        float end = fogEnd(far, IN_CLOUD, depth(welkin, eye));
        float edge = (float) (welkin ? eye - Welkin.FLOOR : Welkin.OVERWORLD_TOP - eye) - SPARE;
        float bare = welkin ? 1 - seaShown(eye) : 1 - undersideShown(eye);
        float kept = end + (Math.min(end, edge) - end) * bare;
        return Math.max(NEAREST, kept);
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
