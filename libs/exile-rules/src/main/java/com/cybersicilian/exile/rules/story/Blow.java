package com.cybersicilian.exile.rules.story;

/**
 * Something loud that befell a place (docs/exile-ai.md § The pace, #1718). The pace times what people do; what the
 * world does it only counts.
 */
public enum Blow {
    RAID(true), INVASION(true), PLOT(true), BEAST(false), DISASTER(false);

    private final boolean people;

    Blow(boolean people) {
        this.people = people;
    }

    /** People's doing, so the pace may hold it; a beast's raid or a storm comes when it comes. */
    public boolean people() {
        return people;
    }
}
