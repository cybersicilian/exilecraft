package com.cybersicilian.exile.rules.perf;

import java.util.Locale;

/**
 * The graphics tiers a player chooses between instead of thirty separate video settings. What each tier sets lives in
 * data (Exile Core's {@code perf/profiles.json}); this is only their order. Pure: no Minecraft classes.
 */
public enum PerfTier {
    LOW, MEDIUM, HIGH, ULTRA;

    /** The tier one step cheaper, or this one when it is already the cheapest. */
    public PerfTier down() {
        return this == LOW ? LOW : values()[ordinal() - 1];
    }

    /** The cheaper of the two. */
    public PerfTier min(PerfTier other) {
        return ordinal() <= other.ordinal() ? this : other;
    }

    /** The lower-case id used in files and commands ({@code low}, {@code ultra}). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The tier with this id, or {@code null}. */
    public static PerfTier byId(String id) {
        for (PerfTier t : values()) if (t.id().equals(id)) return t;
        return null;
    }
}
