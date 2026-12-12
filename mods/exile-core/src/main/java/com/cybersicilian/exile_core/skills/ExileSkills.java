package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FlatBonus;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * The skills API every system and mod reads: levels, flat bonuses, perks, feats. Writing XP goes only through
 * {@link ExileXp#award}; this class never awards.
 */
public final class ExileSkills {
    private ExileSkills() {}

    public static Progress progress(ServerPlayer p) { return ExileXp.of(p).progress(); }

    public static int level(ServerPlayer p, Skill s) { return progress(p).level(s); }

    /** Bonus levels from gear in a skill: they feed its flat bonus only, never perks, gates or XP. */
    public static int bonusLevels(ServerPlayer p, Skill s) { return SkillLevels.of(p, s); }

    /** Bonus levels on any living entity (players, mounts, mobs, Apothic elites). */
    public static int bonusLevels(LivingEntity e, Skill s) { return e == null || s == null ? 0 : SkillLevels.of(e, s); }

    /**
     * A flat bonus, e.g. {@code bonus(p, "mining.dig_speed")} is 0.5 at Mining 99 (+50%). The level sets it, plus any
     * bonus levels the player's gear gives ({@link SkillLevels}), plus direct skill-stat modifiers ({@link SkillStats}).
     */
    public static double bonus(ServerPlayer p, String stat) {
        return bonus((LivingEntity) p, stat);
    }

    /** A flat bonus on any living entity: players read trained level + bonus levels + stat; mobs read bonus levels + stat. */
    public static double bonus(LivingEntity e, String stat) {
        if (e == null || stat == null) return 0.0;
        int dot = stat.indexOf('.');
        Skill s = dot < 0 ? null : Skill.byId(stat.substring(0, dot)).orElse(null);
        if (s == null) return 0.0;
        double fromLevel = 0.0;
        if (e instanceof ServerPlayer p) {
            fromLevel = SkillTable.at99(stat) * progress(p).flatBonusScale(s, SkillLevels.of(p, s));
        } else {
            int bonusLevels = SkillLevels.of(e, s);
            if (bonusLevels > 0) fromLevel = SkillTable.at99(stat) * FlatBonus.scale(1, bonusLevels);
        }
        return Math.max(0.0, fromLevel + SkillStats.stat(e, stat));
    }

    /** Whether the player has taken a perk node, e.g. "mining.tap_test" (kept from a level-up draft). */
    public static boolean has(ServerPlayer p, String nodeId) { return progress(p).has(nodeId); }

    /**
     * The sum of what the player's taken perks grant toward {@code grant}, e.g. {@code granted(p, "inventory.rows")}.
     * Grants are listed on nodes in each skill's table file.
     */
    public static int granted(ServerPlayer p, String grant) {
        int sum = 0;
        for (String node : progress(p).perks()) sum += SkillTable.grants(node).getOrDefault(grant, 0);
        return sum;
    }

    /** Whether the player has taken a feat, e.g. "night_eyes". */
    public static boolean hasFeat(ServerPlayer p, String featId) { return progress(p).hasFeat(featId); }

    public static int ringCap(ServerPlayer p, Skill s) { return progress(p).ringCap(s); }
}
