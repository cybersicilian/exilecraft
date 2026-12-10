package com.cybersicilian.exile.rules.crime;

/**
 * How a witness's report or a player's heat goes away (docs/crime/README.md). Pure.
 */
public final class LawEnds {
    private LawEnds() {}

    /** Why a witness never carries their report to the law. */
    public enum Silence { BRIBED, SCARED_OFF, TALKED_ROUND, BEFRIENDED, KILLED }

    /** How a player's heat with a holding is cleared. */
    public enum Clearance { FINE_PAID, GOODS_RETURNED, SERVED, PARDONED, BRIBED_GUARD }
}
