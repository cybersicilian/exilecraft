package com.cybersicilian.exile.rules.spellcraft;

import java.util.Optional;

/**
 * Concentration (D&D; docs/progression/spellcraft.md, Casting feel): a caster keeps one sustained spell going at a
 * time, whichever kind it is (a Neo Vitae sigil switched on, an Ars Linger or Wall, an Iron's self-buff tagged
 * {@code exile_core:concentration}). Starting a second ends the first. A hit for a quarter of your health or more
 * breaks it, unless a Channeling roll holds it; the Spellguard charm always holds.
 */
public final class Concentration {
    private Concentration() {}

    /** The kinds of sustained spell concentration covers. */
    public enum Kind { SIGIL, ZONE, SELF_BUFF }

    /** One sustained spell: what it is and an id Exile Core uses to end it (a sigil's item id, a zone's entity id). */
    public record Sustained(Kind kind, String id) {}

    /** What starting {@code next} does: it is now the one held, and {@code ended} (if any) stops. */
    public record Change(Sustained held, Optional<Sustained> ended) {}

    public static Change begin(Optional<Sustained> current, Sustained next) {
        return new Change(next, current.filter(c -> !c.equals(next)));
    }

    /** The share of your health one hit must take to test your concentration. */
    public static final float BREAK_SHARE = 0.25f;

    /** The chance a Channeling roll holds concentration through a heavy hit: up to 90% at Channeling 99. */
    public static double holdChance(int channeling) {
        return Math.min(0.9, Math.max(0, channeling) / 110.0);
    }

    /** Whether this hit breaks concentration. {@code roll} is uniform in [0, 1). */
    public static boolean breaks(float damage, float maxHealth, int channeling, boolean spellguard, double roll) {
        if (spellguard || maxHealth <= 0 || damage < maxHealth * BREAK_SHARE) return false;
        return roll >= holdChance(channeling);
    }
}
