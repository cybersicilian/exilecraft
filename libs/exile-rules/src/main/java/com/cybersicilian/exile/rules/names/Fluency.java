package com.cybersicilian.exile.rules.names;

/**
 * How much of a tongue someone knows (docs/languages.md): an ear for any tongue, from the Linguistics level; and study
 * of this one, from hearing and reading it. Either road leads all the way: a traveller who has never trained the skill
 * learns a tongue by living among its people, and a linguist picks most of it up on the first evening.
 */
public final class Fluency {
    /** Study that teaches the whole of a tongue. A line overheard is worth 1, a page read {@link #PAGE}. */
    public static final double FULL = 60, PAGE = 4;
    /** The Linguistics levels its unlocks come at. */
    public static final int FIRST_WORDS_AT = 20, GUESS_AT = 45, READER_AT = 70, POLYGLOT_AT = 99;
    static final double GUESS = 0.15, READER = 0.75, POLYGLOT = 0.5, KIN = 0.5;
    /** Known well enough to be spoken to as one of them. */
    public static final double FLUENT = 0.75;

    private Fluency() {}

    /** Study of a tongue, counting what its best-studied kin teaches of it when the learner can tell they are kin. */
    public static double study(double own, double bestKin, boolean cognates) {
        return Math.min(FULL, cognates ? Math.max(own, own * (1 - KIN) + bestKin * KIN) : own);
    }

    /** The share of a tongue's words known: 0 to 1. {@code ear} is the skill's own share of any tongue. */
    public static double known(int level, double ear, double study) {
        double share = 1 - (1 - clamp(ear)) * (1 - clamp(study / FULL));
        if (level >= FIRST_WORDS_AT) share = Math.max(share, Tongue.COMMON);
        return level >= POLYGLOT_AT && share >= POLYGLOT ? 1 : share;
    }

    /** The share known of a page rather than of speech. */
    public static double reading(int level, double known) {
        return level >= READER_AT && known >= READER ? 1 : known;
    }

    /** How far past what is known a guess reaches. */
    public static double guess(int level) {
        return level >= GUESS_AT ? GUESS : 0;
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
