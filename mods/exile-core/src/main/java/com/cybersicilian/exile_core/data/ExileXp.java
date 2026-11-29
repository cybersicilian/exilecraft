package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.XpMultiplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The one door every skill XP award goes through: meals x home multiplier, and no calories, no XP. Each skill
 * level-up feeds the character level (Skills and perks tab). The vanilla XP bar shows the skill last trained.
 */
public final class ExileXp {
    private ExileXp() {}

    public static PlayerData of(ServerPlayer player) { return player.getData(ExileAttachments.PLAYER); }

    /** Awards {@code baseXp} to {@code skill}; returns the XP actually given. */
    public static long award(ServerPlayer player, Skill skill, double baseXp) {
        if (player instanceof FakePlayer) return 0; // machines (deployers, planes) running on their own train nothing
        PlayerData data = of(player);
        long given = XpMultiplier.award(baseXp, data.multiplier(), !data.calories().empty());
        if (given <= 0) return 0;
        Progress.Gain gain = data.progress().addXp(skill, given);
        report(player, gain);
        data.lastTrained = skill;
        showBar(player, skill);
        com.cybersicilian.exile_core.ledger.Ledger.gained(player, skill, given, gain.leveled());
        return given;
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
        Progress.Gain gain = of(player).progress().grantLevel(skill);
        report(player, gain);
        showBar(player, skill);
        com.cybersicilian.exile_core.ledger.Ledger.gained(player, skill, gain.xp(), true);
    }

    static void report(ServerPlayer player, Progress.Gain gain) {
        if (gain.leveled()) {
            int lvl = gain.skillLevels().get(gain.skillLevels().size() - 1);
            player.displayClientMessage(Component.translatable("exile_core.level_up",
                    Component.translatable("exile_core.skill." + gain.skill().id()), lvl), true);
        }
        if (gain.characterLevelsGained() > 0) {
            Progress p = of(player).progress();
            player.sendSystemMessage(Component.translatable("exile_core.character_level_up", p.characterLevel(),
                    p.perkPointsFree(), p.attributePicksFree()));
            int before = p.characterLevel() - gain.characterLevelsGained();
            if (Feats.earned(p.characterLevel()) > Feats.earned(before)) {
                player.sendSystemMessage(Component.translatable("exile_core.feat_earned", p.featsFree()));
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1f);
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
