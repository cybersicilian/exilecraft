package com.cybersicilian.exile_legends.raids;

/** What draws a band to a town, as its Chronicle line says it (#1719), so players can read why and answer it. */
public enum RaidCause {
    SIZE("its size"), SMOKE("the smoke over it"), OLD_SMOKE("the smoke of years"), RICHES("its riches");

    /** Fills {@code {drew}} in "drawn by {drew}". */
    public final String words;

    RaidCause(String words) {
        this.words = words;
    }
}
