package com.cybersicilian.exile.rules.realm.step;

/**
 * One term of the opinion a vassal drifts toward ({@link Opinion}): what a court day or a map table shows beside the
 * number, one icon each, so a player can see why a vassal is unhappy (CK3's opinion breakdown). The terms sum to the
 * target before it is held to -100..100.
 */
public enum Regard {
    /** The vassal's people's resting opinion of any liege. */
    BASELINE,
    /** Shared leanings minus clashing ones, 12 a point. */
    LEANINGS,
    /** A tithe above the people's fair rate. */
    TITHE,
    /** The vassal's house claims the liege's own title. */
    RIVAL_CLAIM,
    /** Close kin or married into each other's house. */
    KIN,
    /** Seats more than two hops apart. */
    DISTANCE,
    /** The liege keeps more direct vassals than it can heed. */
    CROWDED_COURT,
    /** The liege's house won a holding within the last year. */
    WAR_WON,
    /** The liege's house lost a holding within the last year. */
    WAR_LOST,
    /** The vassal's seat is hungry: fed by the liege's stores, or left to starve. */
    FAMINE,
    /** The liege holds the title with less than full right. */
    LEGITIMACY,
    /** The vassal's house holds a grudge against the liege's. */
    GRUDGE
}
