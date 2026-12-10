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

    /** What a fence pays for goods its town bans, of their honest price (#2720): the risk of carrying them in. */
    public static final double FENCE_PAYS = 1.25;
    /** Night Market (Smuggling 70): the week's wanted banned good, sold to the fence after dark, at this many times. */
    public static final double WANTED_PAYS = 2.0;
    /** The Smuggling levels of the unlocks and perks that #2720 wires. */
    public static final int CONTRABAND_ATLAS = 20, DEAD_DROP = 65, NIGHT_MARKET = 70, SMUGGLERS_COVE = 90, SMUGGLERS_ROAD = 99;
    /** Smuggler's Road: runs past a town's toll posts with its banned goods unfound before its guards stop searching you. */
    public static final int ROAD_RUNS = 10;
    /** Days in the fence's week, for the good it wants. */
    public static final int WEEK = 7;

    private ContrabandRules() {}

    /** What a fence pays for {@code honest} copper of goods its town bans; the wanted good, after dark, pays more. */
    public static long fencePays(long honest, boolean wanted) {
        return Math.round(Math.max(0, honest) * (wanted ? WANTED_PAYS : FENCE_PAYS));
    }

    /**
     * Which of {@code count} banned goods a town's fence wants this week: the same all week for everyone, by the
     * town's {@code seed} and the {@code day}. -1 when there are none.
     */
    public static int wanted(long seed, long day, int count) {
        if (count <= 0) return -1;
        long week = Math.floorDiv(day, WEEK);
        long h = seed * 0x9E3779B97F4A7C15L + week * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        return (int) Math.floorMod(h, (long) count);
    }

    /** Whether a run count has made a town's road the smuggler's own. */
    public static boolean roadOwned(int runs) {
        return runs >= ROAD_RUNS;
    }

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
