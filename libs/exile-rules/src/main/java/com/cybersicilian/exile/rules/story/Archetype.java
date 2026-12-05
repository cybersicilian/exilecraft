package com.cybersicilian.exile.rules.story;

/**
 * What kind of questline it is: the Skyrim structure it borrows (docs/exile-ai.md § Skyrim's part). An
 * {@link #ORDER_LINE} wraps another questline, a house's crisis, in service that climbs the R8 titles.
 */
public enum Archetype {
    /** An heirloom lost or taken: bring it home, keep it, or buy it back. */
    RECOVERY,
    /** Kin slain or a town sacked: blood for blood, or weregild. */
    VENGEANCE,
    /** A broken pact: find who did it and what to do with the proof. */
    INVESTIGATION,
    /** A claim on a title someone else holds. */
    SUCCESSION,
    /** Vassals against a hard liege: petition, side with the liege, or expose them. */
    UNREST,
    /** A real war: fight for a side, or carry the peace. */
    WAR_LINE,
    /** A fallen house's blood in another house: inherit, take the heirloom, or take the seat. */
    INHERITANCE,
    /** A person's own arc: a famed figure's atonement, a wronged figure's want. */
    FIGURE_ARC,
    /** The board given a reason: a town that is hungry, or was sacked within memory, needs relief or its tithe
     * remitted, and its lord asks. */
    BOARD,
    /** A people who deal with players offers a relic for a deed with a price. */
    BARGAIN,
    /** A house's line: service up the titles, then its crisis. */
    ORDER_LINE,
    /** A beast that still raids (#1680): slay it in its lair for the house it wronged, or see its prey through. */
    BOUNTY
}
