package com.cybersicilian.exile.rules.story;

/**
 * The shapes a questline's story can take, Skyrim's leader arcs in our terms (docs/exile-ai.md). A shape decides the
 * REVERSAL beat. {@link #CURSE} waits on curse facts in the history (#1665's gaps); no hook offers it yet.
 */
public enum ArcShape {
    RESTORATION, BETRAYAL, SUCCESSION, VENGEANCE, REDEMPTION, CURSE, EXILE_AND_RETURN, INHERITANCE, INVESTIGATION
}
