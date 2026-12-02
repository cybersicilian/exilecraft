package com.cybersicilian.exile.rules.realm.model;

/** A holding's rank. Liege links always point to a strictly higher rank. */
public enum Rank {
    BARONY, DUCHY, KINGDOM;

    /** One rank up, capped at a kingdom (the R1 table). */
    public Rank up() {
        return this == BARONY ? DUCHY : KINGDOM;
    }
}
