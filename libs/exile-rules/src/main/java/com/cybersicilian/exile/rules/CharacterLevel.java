package com.cybersicilian.exile.rules;

/**
 * The one character level, 1 to {@link #MAX_LEVEL}, read off how far every skill has got. A skill is worth the sum of
 * the levels it has reached, {@link #SKILL_XP} at 99, superskills included. The curve is scaled to the number of
 * skills, so 999 is reached exactly when every skill and superskill is at 99 (Ian, 2 Dec 2026), however many there are.
 * Its shape is Skyrim's: going from L to L+1 costs in proportion to 12.5 x L + 62.5. A Legendary skill counts as 99,
 * so a reset gives no more character XP and takes none away.
 */
public final class CharacterLevel {

    /** The highest character level. */
    public static final int MAX_LEVEL = 999;
    /** Character XP a skill is worth at 99: 2 + 3 + ... + 99. */
    public static final int SKILL_XP = sumTo(XpCurve.MAX_LEVEL) - 1;

    /** The curve's cost from level 1 to 999 before it is scaled. */
    private static final double RAW_TOTAL = raw(MAX_LEVEL);
    private static volatile int skills = 142;

    private CharacterLevel() {}

    /**
     * How many skills feed the character level, superskills included; the skills table says so on each load. Bonus
     * skills (Social, Overachiever: {@link Skill#levelled} false) are left out, so 999 never needs them.
     */
    public static void skills(int count) { if (count > 0) skills = count; }

    /** The character XP of every skill at 99: what level {@link #MAX_LEVEL} takes. */
    public static double total() { return (double) skills * SKILL_XP; }

    private static int sumTo(int level) { return level * (level + 1) / 2; }

    private static double raw(int level) {
        double l = Math.max(1, level) - 1;
        return 6.25 * l * (l + 1) + 62.5 * l;
    }

    /** True when {@code level} is the cap, so there is no next level to show progress toward. */
    public static boolean isMax(int level) { return level >= MAX_LEVEL; }

    /** Character XP needed to go from {@code level} to {@code level + 1}. */
    public static double costToNext(int level) { return xpForLevel(level + 1) - xpForLevel(level); }

    /** Total character XP needed to reach {@code level} from level 1; the whole of {@link #total} from 999 up. */
    public static double xpForLevel(int level) { return xpForLevel(level, total()); }

    /** {@link #xpForLevel} where {@code total} is what level 999 takes: for a character, {@link Progress#characterTotal}. */
    public static double xpForLevel(int level, double total) {
        return level >= MAX_LEVEL ? total : raw(level) / RAW_TOTAL * total;
    }

    public static int levelForXp(double xp) { return levelForXp(xp, total()); }

    /** The level for {@code xp} where {@code total} is what level 999 takes. */
    public static int levelForXp(double xp, double total) {
        if (!(xp > 0)) return 1;
        int low = 1, high = MAX_LEVEL;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (xp >= xpForLevel(mid, total)) low = mid; else high = mid - 1;
        }
        return low;
    }

    /**
     * The character XP of a skill that began at level {@code start} and has reached {@code level}. Levels it started
     * with never count (Ian, 2 Dec 2026): {@link Progress#characterTotal} leaves them out too.
     */
    public static int xpForSkill(int start, int level) {
        return Math.max(0, sumTo(Math.min(level, XpCurve.MAX_LEVEL)) - sumTo(Math.max(1, start)));
    }

    /** The character XP a skill started at {@code start} is worth no more: the levels it began with. */
    static int startXp(int start) { return sumTo(Math.max(1, start)) - 1; }
}
