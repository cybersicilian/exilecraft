package com.cybersicilian.exile.rules.weather;

/**
 * Lightning seeks exposed metal (idea 9, #876): out under a thunderstorm, each piece of metal gear you carry in hand or
 * wear raises the chance a strike finds you, checked every {@link #CHECK_SECONDS} seconds. Carrying a lightning rod
 * (a copper rod modifier) draws the strike to the rod instead: it lands, but harmlessly. Under a roof, or with no
 * metal, nothing seeks you. Draft numbers (rule 10).
 */
public final class Lightning {
    private Lightning() {}

    public static final int CHECK_SECONDS = 10;
    /** Chance per check added by each exposed metal piece. */
    public static final double PER_PIECE = 0.015;
    /** The chance never passes this per check. */
    public static final double MAX_CHANCE = 0.12;

    public enum Outcome { NONE, STRUCK, DRAWN }

    /** The chance per check that a strike seeks this player. */
    public static double chance(int metalPieces, boolean thundering, boolean underSky) {
        if (!thundering || !underSky || metalPieces <= 0) return 0;
        return Math.min(MAX_CHANCE, metalPieces * PER_PIECE);
    }

    /** One check: {@code roll} in [0, 1). A rod turns a strike into a drawn one. */
    public static Outcome check(int metalPieces, boolean thundering, boolean underSky, boolean rod, double roll) {
        if (roll >= chance(metalPieces, thundering, underSky)) return Outcome.NONE;
        return rod ? Outcome.DRAWN : Outcome.STRUCK;
    }
}
