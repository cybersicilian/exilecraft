package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * Overachiever (Ian, 2026-12-03; docs/progression/skills-niche-11.md): every point of skill XP earned past level 99, in
 * any other skill, is Overachiever XP too. It is a bonus skill: like Social it never feeds the character level, so 999
 * needs none of it ({@link Skill#levelled}). Its flat bonus speeds the climb back of a skill made Legendary.
 * <p>Perks while you train a skill at 99 (any award to it in the last ten seconds; #2421):
 * <ul>
 *   <li><b>Muscle Memory</b>: tools wear 15% slower ({@code PassiveWork.wear}).</li>
 *   <li><b>No Days Off</b>: calories burn 10% slower ({@code FoodEvents}).</li>
 * </ul>
 */
public final class Overachiever {
    /** Named here as a bonus skill, so it stays out of the character level even before its table file loads. */
    public static final Skill SKILL = Skill.of("overachiever", Skill.Area.ODD, false);

    public static final String MUSCLE_MEMORY = "overachiever.muscle_memory", NO_DAYS_OFF = "overachiever.no_days_off";
    static final long TRAINING = 200;
    static final double SPARED = 0.15, APPETITE = 0.9;
    /** When each player last trained a skill at 99. */
    private static final Map<UUID, Long> AT_MAX = new ConcurrentHashMap<>();

    private Overachiever() {}

    private static boolean trainingAtMax(ServerPlayer p) {
        Long at = AT_MAX.get(p.getUUID());
        return at != null && p.level().getGameTime() - at <= TRAINING && NicheActs.real(p);
    }

    /** Muscle Memory: the extra share of each point of wear a tool is spared. */
    public static double spareWear(ServerPlayer p) { return trainingAtMax(p) && ExileSkills.has(p, MUSCLE_MEMORY) ? SPARED : 0; }

    /** No Days Off: the share of the usual calorie burn the player pays. */
    public static double appetite(ServerPlayer p) { return trainingAtMax(p) && ExileSkills.has(p, NO_DAYS_OFF) ? APPETITE : 1; }

    /** The XP multiplier Overachiever gives an award to {@code skill}: its bonus, for a Legendary skill only. */
    public static double lift(ServerPlayer p, Skill skill) {
        if (skill == SKILL || ExileSkills.progress(p).legendary(skill) <= 0) return 1;
        return 1 + ExileSkills.bonus(p, "overachiever.legendary_xp");
    }

    /** After {@code skill}, which had {@code before}, gained {@code given}: what crossed or lay past 99 goes to Overachiever. */
    public static void after(ServerPlayer p, Skill skill, long before, long given) {
        if (skill == SKILL || skill.isSuper()) return;
        if (given > 0 && ExileSkills.level(p, skill) >= XpCurve.MAX_LEVEL) AT_MAX.put(p.getUUID(), p.level().getGameTime());
        ExileXp.credit(p, SKILL, XpCurve.pastMax(before, given));
    }
}
