package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;

/** A shooting star earns one use. Keep the balance and the three nights with the active sleeper. */
final class StarWishes {
    private static final String BANK = "wishes";
    private StarWishes() {}

    private static boolean gazing(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.isScoping() && p.getXRot() <= -30
                && NicheActs.real(p) && LocalSky.isNightAt(p.level(), p.blockPosition())
                && !com.cybersicilian.exile_core.world.weather.Sky.rainingNear(p.level(),p.blockPosition()) && p.level().canSeeSky(p.blockPosition().above());
    }

    static boolean room(CompoundTag data, String key, long night) {
        return data.getInt(BANK) < 3 && (!data.contains(key) || data.getLong(key) < night);
    }

    static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0 || !gazing(p)) return;
        int ticks = p.getTicksUsingItem();
        if (ticks < 40) return;
        long night = LocalSky.localDayAt(p.level(), p.blockPosition());
        CompoundTag data = PerkAction.state(p);
        if (room(data, MAKE_A_WISH, night) && ExileSkills.has(p, MAKE_A_WISH)) {
            grant(p, MAKE_A_WISH, night, 5);
            return;
        }
        if (ticks >= 200 && room(data, METEOR_WATCH, night) && ExileSkills.has(p, METEOR_WATCH)) {
            grant(p, METEOR_WATCH, night, 5);
            return;
        }
        if (!room(data, STAR_CROSSED, night) || !ExileSkills.has(p, STAR_CROSSED)) return;
        ServerPlayer nearest = null;
        double distance = 144;
        for (ServerPlayer peer : p.serverLevel().players()) {
            double d = peer.distanceToSqr(p);
            if (peer == p || d > distance || !gazing(peer) || peer.getTicksUsingItem() < 40
                    || !p.hasLineOfSight(peer) || peer.isInvisibleTo(p) || p.isInvisibleTo(peer)) continue;
            long local = LocalSky.localDayAt(peer.level(), peer.blockPosition());
            if (!room(PerkAction.state(peer), STAR_CROSSED, local)) continue;
            nearest = peer;
            distance = d;
        }
        if (nearest != null) {
            grant(p, STAR_CROSSED, night, 7);
            grant(nearest, STAR_CROSSED, LocalSky.localDayAt(nearest.level(), nearest.blockPosition()), 0);
        }
    }

    private static void grant(ServerPlayer p, String key, long night, int xp) {
        CompoundTag data = PerkAction.state(p);
        if (!earn(data, key, night)) return;
        if (xp > 0) ExileXp.awardFirst(p, Skill.named("stargazing"), xp, key + ":" + night);
        var at = p.getEyePosition().add(p.getLookAngle().scale(14));
        var across = p.getLookAngle().yRot(1.5707964F);
        for (int i = -5; i <= 5; i++) {
            var v = at.add(across.x * i * .12, -.07 * i, across.z * i * .12);
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, v.x, v.y, v.z, 1, .01, .01, .01, .001);
        }
        PerkAction.tell(p, p, "✦  " + data.getInt(BANK) + "/3");
    }

    static boolean earn(CompoundTag data, String key, long night) {
        if (!room(data, key, night)) return false;
        data.putLong(key, night);
        data.putInt(BANK, data.getInt(BANK) + 1);
        return true;
    }

    static boolean spend(CompoundTag data) {
        int n = data.getInt(BANK);
        if (n <= 0) return false;
        data.putInt(BANK, n - 1);
        return true;
    }

    static boolean available(ServerPlayer p) {
        return PerkAction.state(p).getInt(BANK)>0;
    }
}
