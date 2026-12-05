package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.company.CompanyConfig;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * Social (Ian, 2026-12-03; docs/progression/skills-niche-11.md): playing in a party. Skill XP earned with a party
 * member within the party's share range ({@link CompanyConfig#shareRange}) gives a tenth of it again as Social XP.
 * It is a bonus skill: it never feeds the character level, so 999 is reached without it ({@link Skill#levelled}).
 * Its flat bonus is the party's: members near someone with Social earn more skill XP.
 */
public final class Social {
    /** Named here as a bonus skill, so it stays out of the character level even before its table file loads. */
    public static final Skill SKILL = Skill.of("social", Skill.Area.ODD, false);
    /** The share of an award's base XP that is Social XP when a party member is near. */
    public static final double SHARE = 0.1;

    private Social() {}

    /** The XP multiplier the best Social near {@code p} in its party gives every award: 1 with no one near. */
    public static double lift(ServerPlayer p) {
        double best = 0;
        for (ServerPlayer o : fellowsNear(p)) best = Math.max(best, ExileSkills.bonus(o, "social.party_xp"));
        return 1 + best;
    }

    /** After an award of {@code baseXp} to {@code skill}: with a party member near, a share of it trains Social. */
    public static void after(ServerPlayer p, Skill skill, double baseXp) {
        if (!skill.levelled() || baseXp <= 0 || fellowsNear(p).isEmpty()) return;   // bonus skills don't feed each other
        ExileXp.award(p, SKILL, baseXp * SHARE);
    }

    /** {@code p}'s party members awake within the share range, {@code p} left out. */
    private static List<ServerPlayer> fellowsNear(ServerPlayer p) {
        List<ServerPlayer> near = Fellows.partyNear(p, p.position(), CompanyConfig.shareRange());
        return near.subList(1, near.size());
    }
}
