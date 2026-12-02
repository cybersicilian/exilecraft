package com.cybersicilian.exile.rules.realm.event;

/** A pointer at the event that caused something: claims, grudges and artifacts cite their causes. */
public record Cause(long eventId, int turn) {
    /** For facts laid down at genesis, before any event. */
    public static final Cause GENESIS = new Cause(-1, 0);
}
