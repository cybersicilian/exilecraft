package com.cybersicilian.exile.rules.story;

/**
 * What an objective asks a player to do: only verbs the pack already has (docs/exile-ai.md § What a questline is).
 * Each belongs to one {@link Approach}. A questline's endings each use a different verb and between them at least two
 * approaches (README rule 13, many roads).
 */
public enum Verb {
    REACH(Approach.SEEK, Kind.LAND),
    TALK(Approach.WORD, Kind.LIVING),
    RECOVER(Approach.SEEK, Kind.ARTIFACT),
    DELIVER(Approach.WORD, Kind.LIVING),
    DEFEND(Approach.FORCE, Kind.TOWN),
    /** Bring someone or something ({@link Objective#with()}) safe to a town. */
    ESCORT(Approach.FORCE, Kind.TOWN),
    SLAY(Approach.FORCE, Kind.LIVING),
    FIND(Approach.SEEK, Kind.LIVING),
    READ(Approach.SEEK, Kind.LAND),
    /** Lift an heirloom, or a proof ({@link Objective.Carry#PROOF}) from the land it is kept in, unseen (R10). */
    TAKE(Approach.STEALTH, Kind.ARTIFACT_OR_PROOF);

    /** How a thing is done: by arms, by word, unseen, or by going and looking. */
    public enum Approach { FORCE, WORD, STEALTH, SEEK }

    /**
     * What the objective's target must be. A {@code LAND} is a land or a site in one (a tomb, a battlefield, a lair); a
     * {@code LIVING} target is a living person, or a living beast to find or slay.
     */
    public enum Kind { LAND, LIVING, ARTIFACT, TOWN, ARTIFACT_OR_PROOF }

    private final Approach approach;
    private final Kind target;

    Verb(Approach approach, Kind target) {
        this.approach = approach;
        this.target = target;
    }

    public Approach approach() { return approach; }

    public Kind target() { return target; }
}
