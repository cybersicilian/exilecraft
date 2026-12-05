package com.cybersicilian.exile.rules.story;

/**
 * The parts a questline casts from the ledger, Skyrim's quest aliases in our terms (docs/exile-ai.md § Skyrim's part).
 * A hook fills the roles its facts give; the director adds {@link #HOME} and {@link #LIEGE} where the ledger has them.
 */
public enum Role {
    /** Who asks: the wronged house's ruler, a bargainer, a claimant's house. */
    PATRON,
    /** Who the deed is aimed at: a killer, a rival ruler, the enemy of a bargainer. */
    TARGET,
    /** Who stands in the way: the holder of a taken heirloom, a betrayer. */
    RIVAL,
    CLAIMANT,
    /** The person who holds a contested title now. */
    HOLDER,
    HEIR,
    /** A third party who saw it: a house that witnessed a war's end. */
    WITNESS,
    /** The dead the wrong was done to, for the telling; never an objective's target. */
    FALLEN,
    /** The person a figure arc is about. */
    FIGURE,
    /** The liege above a contested or restless holding, who can hear a petition. */
    LIEGE,
    ATTACKER,
    DEFENDER,
    PRIZE,
    GOAL,
    WAR,
    /** Where it happened or must be done: a land. */
    PLACE,
    /** The patron's seat town, where service is done and deliveries end. */
    HOME,
    /** A town at stake: the goal's seat town in a war. */
    TOWN,
    /** A place the history made where it happened or must be done: the field a parent fell on, the tomb of an
     * heirloom's maker, a ruin, a lair (#1680). The shape's reversal goes there before the land. */
    SITE,
    /** A beast that still lives (#1682). */
    BEAST
}
