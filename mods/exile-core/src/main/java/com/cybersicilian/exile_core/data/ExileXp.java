package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillTree;
import com.cybersicilian.exile.rules.TrainingPace;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.XpMultiplier;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Overachiever;
import com.cybersicilian.exile_core.skills.SkillTable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The one door every skill XP award goes through: meals x home multiplier, and no calories, no XP (with bodily needs
 * off, body.Needs, the home alone and no calorie gate). Fractions of a point carry to the skill's next award. Every
 * skill's level feeds the character level (Skills and perks tab), but for the bonus skills (Social, Overachiever). A superskill
 * follows the average of the skills under it ({@link SkillTree}). The vanilla XP bar shows the skill last trained.
 */
public final class ExileXp {
    private ExileXp() {}

    public static PlayerData of(ServerPlayer player) { return player.getData(ExileAttachments.PLAYER); }

    private static final java.util.List<java.util.function.ToDoubleFunction<ServerPlayer>> BOOSTS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** A multiplier on every skill's XP while it holds (the scholar's draught, #718); 1 when it doesn't apply. */
    public static void boost(java.util.function.ToDoubleFunction<ServerPlayer> factor) { BOOSTS.add(factor); }

    private static double boost(ServerPlayer player) {
        double f = 1;
        for (var b : BOOSTS) f *= b.applyAsDouble(player);
        return f;
    }

    private static final java.util.List<java.util.function.BiConsumer<ServerPlayer, Skill>> TRAINED =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Told of every award that gave XP: the player and the skill it trained (never a superskill). */
    public static void onTrained(java.util.function.BiConsumer<ServerPlayer, Skill> listener) { TRAINED.add(listener); }

    /** Awards {@code baseXp} to {@code skill}; returns the XP actually given. */
    public static long award(ServerPlayer player, Skill skill, double baseXp) {
        if (player instanceof FakePlayer) return 0; // machines (deployers, planes) running on their own train nothing
        PlayerData data = of(player);
        data.setNeedsOff(com.cybersicilian.exile_core.body.Needs.off(player));
        Skill above = SkillTable.tree().over(skill).orElse(null);
        double learning = above == null ? 1 : 1 + ExileSkills.bonus(player, above.id() + ".learning");
        double bonus = com.cybersicilian.exile_core.skills.Social.lift(player)
                * com.cybersicilian.exile_core.skills.Overachiever.lift(player, skill);   // the bonus skills' flat bonuses
        bonus *= com.cybersicilian.exile.rules.Foundation.factor(data.progress(), skill);   // its foundation: faster behind, braked far ahead
        // Past mastery, pace the recipient of the one-for-one credit, shared across mastered skills.
        int current = data.progress().level(skill);
        Skill recipient = current == XpCurve.MAX_LEVEL ? Overachiever.SKILL : skill;
        int level = recipient == skill ? current : data.progress().level(recipient);
        long tick = player.level().getGameTime();
        long room = data.training.room(recipient.id(), level, tick);
        long toCap = XpCurve.xpForLevel(XpCurve.MAX_LEVEL) - data.xp(skill);
        boolean crossing = current < XpCurve.MAX_LEVEL && room > toCap && skill != Overachiever.SKILL;
        int overflowLevel = crossing ? data.progress().level(Overachiever.SKILL) : 0;
        if (crossing) {
            long extra = data.training.room(Overachiever.SKILL.id(), overflowLevel, tick);
            room = toCap + Math.min(room - toCap, extra);
        }
        if (room <= 0) return 0;
        double earned = XpMultiplier.earned(baseXp * boost(player) * learning * bonus, data.multiplier(),
                !data.calories().empty(), data.needsOff());
        long given = data.xpCarry().take(skill, Math.min(room, earned * TrainingPace.factor(skill.id(), level)));
        if (given <= 0) return 0;
        // The party's rubber band (company.Band): past the ceiling the XP waits in the skill's cache; with room, it pays back.
        com.cybersicilian.exile.rules.company.RubberBand.Split band = com.cybersicilian.exile_core.company.Band.pass(player, skill, given, room);
        data.training.spend(recipient.id(), level, band.toSkill() + band.cached());
        if (band.toSkill() <= 0) {
            com.cybersicilian.exile_core.ledger.Ledger.held(player, skill, band.cached());
            return 0;
        }
        given = band.toSkill();
        if (crossing && given > toCap)
            data.training.spend(Overachiever.SKILL.id(), overflowLevel, given - toCap);
        SkillTable.tree().headStart(data.progress(), skill);
        long before = data.progress().xp(skill);
        Progress.Gain gain = data.progress().addXp(skill, given);
        report(player, gain);
        data.lastTrained = skill;
        showBar(player, skill);
        com.cybersicilian.exile_core.ledger.Ledger.gained(player, skill, given, gain.leveled());
        feedSuper(player, above);
        com.cybersicilian.exile_core.event.NicheActs.taught(player, skill);
        com.cybersicilian.exile_core.skills.Overachiever.after(player, skill, before, given);   // XP past 99
        com.cybersicilian.exile_core.skills.Social.after(player, skill, baseXp);                // XP earned in a party
        for (var t : TRAINED) t.accept(player, skill);
        return given;
    }

    /**
     * Adds XP already earned through {@link #award} to another skill (Overachiever's share of XP past 99): no multiplier,
     * calories or rubber band a second time.
     */
    public static void credit(ServerPlayer player, Skill skill, long xp) {
        if (xp <= 0 || player instanceof FakePlayer) return;
        Progress.Gain gain = of(player).progress().addXp(skill, xp);
        report(player, gain);
        com.cybersicilian.exile_core.ledger.Ledger.gained(player, skill, xp, gain.leveled());
    }

    /** Brings a superskill to the average of the skills under it, one of which just gained. The HUD hears of it only when it levels. */
    private static void feedSuper(ServerPlayer player, Skill above) {
        if (above == null) return;
        Progress.Gain gain = SkillTable.tree().settle(of(player).progress(), above);
        if (gain.xp() <= 0) return;
        report(player, gain);
        if (gain.leveled()) com.cybersicilian.exile_core.ledger.Ledger.gained(player, above, gain.xp(), true);
    }

    /**
     * Awards XP for a first (making an item, cooking a dish, a bestiary stage, a species): five times, once.
     * {@code key} names the first, e.g. "make:minecraft:bread".
     */
    public static long awardFirst(ServerPlayer player, Skill skill, double baseXp, String key) {
        return award(player, skill, baseXp * of(player).progress().first(key));
    }

    /** Raises a skill one level directly (a treatise): no multiplier, no calories needed. */
    public static void grantLevel(ServerPlayer player, Skill skill) {
        skill = com.cybersicilian.exile_core.skills.Overachiever.extraCredit(player, skill);   // a skill at 99: Extra Credit
        Progress.Gain gain = of(player).progress().grantLevel(skill);
        report(player, gain);
        showBar(player, skill);
        com.cybersicilian.exile_core.ledger.Ledger.gained(player, skill, gain.xp(), true);
        feedSuper(player, SkillTable.tree().over(skill).orElse(null));
    }

    static void report(ServerPlayer player, Progress.Gain gain) {
        com.cybersicilian.exile_core.skills.Bravery.gained(player, gain);
        // No text (one-mod rule: feedback is diegetic). A skill level shows as the HUD ticker's gold flash; a
        // character level rings out, deals the next level-up draft, and the Ledger's bookmark glows on the HUD until
        // every offer is chosen from.
        if (gain.leveled()) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5f, 1.5f);
        }
        if (gain.characterLevelsGained() > 0) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1f);
            com.cybersicilian.exile_core.skills.SkillDraft.dealIfNeeded(player);
            com.cybersicilian.exile_core.company.Fellows.levelChanged(player);   // the party's average and ceilings move
        }
    }

    /** The vanilla bar is a gauge of the last trained skill's progress to its next level; vanilla XP stays at zero. */
    public static void showBar(ServerPlayer player, Skill skill) {
        long xp = of(player).xp(skill);
        int level = XpCurve.levelForXp(xp);
        long from = XpCurve.xpForLevel(level);
        long to = level >= XpCurve.MAX_LEVEL ? from : XpCurve.xpForLevel(level + 1);
        float progress = to == from ? 1f : (float) (xp - from) / (to - from);
        player.connection.send(new ClientboundSetExperiencePacket(progress, 0, level));
    }
}
