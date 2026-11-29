package com.cybersicilian.exile.rules;

/**
 * The one character level, from 1 with no cap (Ian, 29 Nov 2026: "there should NOT be a level cap"), fed by every
 * skill as in Skyrim (Skills and perks tab). Each time a skill gains a level you gain character XP equal to that
 * skill's new level; going from L to L+1 costs 12.5 x L + 62.5. Skills stop at 99, but a Legendary reset levels a
 * skill again, so the character level keeps climbing, and with it the perk point, attribute pick and feat each brings.
 */
public final class CharacterLevel {

    private CharacterLevel() {}

    /** Character XP needed to go from {@code level} to {@code level + 1}. */
    public static double costToNext(int level) {
        return 12.5 * level + 62.5;
    }

    /** Total character XP needed to reach {@code level} from level 1. */
    public static double xpForLevel(int level) {
        long l = Math.max(1, level) - 1L;
        // sum_{k=1}^{l} (12.5k + 62.5) = 12.5 l(l+1)/2 + 62.5 l
        return 6.25 * l * (l + 1) + 62.5 * l;
    }

    public static int levelForXp(double xp) {
        if (!(xp > 0)) return 1;
        // invert 6.25 l^2 + 68.75 l = xp for l = level - 1, then settle the rounding
        int level = (int) Math.floor((-68.75 + Math.sqrt(68.75 * 68.75 + 25 * xp)) / 12.5) + 1;
        level = Math.max(1, level);
        while (level > 1 && xp < xpForLevel(level)) level--;
        while (level < Integer.MAX_VALUE && xp >= xpForLevel(level + 1)) level++;
        return level;
    }

    /** Character XP gained when a skill reaches {@code newSkillLevel}. */
    public static int xpForSkillLevelUp(int newSkillLevel) {
        return Math.max(0, newSkillLevel);
    }
}
