package com.cybersicilian.exile.rules.crime;

/**
 * Banned goods and the searches for them (#2645; docs/crime/contraband.md). Which goods are banned is data in Exile
 * Commons (item tags by {@link Grade}); this holds who bans which grade and the search's numbers. Pure: no Minecraft
 * types.
 */
public final class ContrabandRules {
    /** How banned a good is: grave goods are banned wherever smuggling is a crime, vice only under a strict charter. */
    public enum Grade { GRAVE, VICE }

    /** The chance a toll post searches a player passing it, before Smuggling's bonus. */
    public static final double TOLL_SEARCH = 0.5;
    /** Nothing to See (Smuggling 5): the chance each banned stack is missed. */
    public static final double MISSED = 0.35;
    /** Hidden Compartment (Smuggling 45): the level from which the pack's last slot is never searched. */
    public static final int HIDDEN_COMPARTMENT = 45;
    /** How far a led pack animal may stand from its leader and still be searched with them. */
    public static final double PACK_REACH = 10;
    /** The garnet copper a step of Smuggling's training level is worth, and the most levels. */
    public static final long TRAIN_STEP = 100;
    public static final int TRAIN_LEVELS = 8;

    private ContrabandRules() {}

    /** Whether a holding of this charter bans goods of this grade. */
    public static boolean bans(Charter charter, Grade grade) {
        if (!charter.counts(CrimeKind.SMUGGLING)) return false;
        return grade == Grade.GRAVE || charter.temper() == Charter.Temper.STRICT;
    }

    /** A toll post's chance to search, less Smuggling's {@code smuggling.chance_guard_searches} bonus (0 to 1). */
    public static double tollSearch(double lessBonus) {
        return Math.max(0, TOLL_SEARCH * (1 - Math.max(0, Math.min(1, lessBonus))));
    }

    /** The training level for slipping goods worth {@code copper} past a search: by hundreds, 1 to 8. */
    public static int trainLevel(long copper) {
        return (int) Math.max(1, Math.min(TRAIN_LEVELS, Math.max(0, copper) / TRAIN_STEP));
    }
}
