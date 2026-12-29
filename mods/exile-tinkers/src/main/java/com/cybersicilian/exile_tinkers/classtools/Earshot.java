package com.cybersicilian.exile_tinkers.classtools;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

/**
 * Who hears the Bard's instruments (#542): every player within earshot, the player too. The horn's call and the lute's
 * song both act on this set and train Performance by how many others heard them, so playing to an empty room trains
 * little. Each completed bar builds Inspiration for a longer refrain.
 */
final class Earshot {
    /** Performance XP for playing at all, and for each other player who hears it. */
    static final double XP_BASE = 2.0;
    static final double XP_PER_LISTENER = 3.0;

    private Earshot() {
    }

    static List<Player> listeners(Player player, double range) {
        return player.level().getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(range),
                p -> p.isAlive() && p.distanceToSqr(player) <= range * range);
    }

    /** Gives every listener the effect ({@code held}: the player keeps it up, so no countdown), trains the player's Performance by the audience; returns the audience. */
    static int play(Player player, double range, Holder<MobEffect> effect, int ticks, boolean held, double xpScale) {
        List<Player> heard = listeners(player, range);
        if (player instanceof ServerPlayer musician) {
            // One call per horn blast or completed bar. Keep any fraction after the refrain.
            var state = com.cybersicilian.exile_core.event.NicheActs.memo(musician);
            var phrase = SkillGains.phrase(state.getDouble("inspiration"),
                    ExileSkills.bonus(musician, "performance.inspiration"), ticks,
                    ExileSkills.bonus(musician, "performance.song_duration"));
            state.putDouble("inspiration", phrase.remaining());
            ticks = phrase.ticks();
            if (phrase.refrain()) {
                musician.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE,
                        musician.getX(), musician.getEyeY() + 0.5, musician.getZ(), 5, 0.5, 0.2, 0.5, 0);
            }
        }
        for (Player p : heard) {
            p.addEffect(new MobEffectInstance(effect, ticks, 0, held, true), player);
        }
        if (player instanceof ServerPlayer sp) {
            ExileXp.award(sp, Skill.PERFORMANCE, xpScale * (XP_BASE + XP_PER_LISTENER * (heard.size() - 1)));
        }
        return heard.size();
    }
}
