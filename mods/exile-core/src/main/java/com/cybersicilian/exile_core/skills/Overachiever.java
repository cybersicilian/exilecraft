package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;

/**
 * Overachiever (Ian, 2026-12-03; docs/progression/skills-niche-11.md): every point of skill XP earned past level 99, in
 * any other skill, is Overachiever XP too. It is a bonus skill: like Social it never feeds the character level, so 999
 * needs none of it ({@link Skill#levelled}). Its flat bonus speeds the climb back of a skill made Legendary.
 */
public final class Overachiever {
    /** Named here as a bonus skill, so it stays out of the character level even before its table file loads. */
    public static final Skill SKILL = Skill.of("overachiever", Skill.Area.ODD, false);

    private Overachiever() {}

    /** The XP multiplier Overachiever gives an award to {@code skill}: its bonus, for a Legendary skill only. */
    public static double lift(ServerPlayer p, Skill skill) {
        if (skill == SKILL || ExileSkills.progress(p).legendary(skill) <= 0) return 1;
        return 1 + ExileSkills.bonus(p, "overachiever.legendary_xp");
    }

    /** After {@code skill}, which had {@code before}, gained {@code given}: what crossed or lay past 99 goes to Overachiever. */
    public static void after(ServerPlayer p, Skill skill, long before, long given) {
        if (skill == SKILL || skill.isSuper()) return;
        ExileXp.credit(p, SKILL, XpCurve.pastMax(before, given));
    }
}
