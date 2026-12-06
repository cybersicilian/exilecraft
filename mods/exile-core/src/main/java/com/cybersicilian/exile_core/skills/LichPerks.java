package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * The Lich's perks that need no servants or souls (#2421): Chill Touch (your own blows frost a foe and slow it). The
 * servant and soul perks wait in perk_status/deferred.json for the raising system.
 */
public final class LichPerks {
    public static final String CHILL_TOUCH = "lich.chill_touch";
    /** Chill Touch: Slowness I for three seconds, renewed by each blow. */
    static final int CHILL_TICKS = 60, CHILL_LEVEL = 0;

    private LichPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LichPerks::onHurt);
    }

    /** A blow struck by the player's own hand (not a shot or a spell) that landed frosts what it hit. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || e.getNewDamage() <= 0 || !NicheActs.real(p)) return;
        LivingEntity hit = e.getEntity();
        if (hit == p || !ExileSkills.has(p, CHILL_TOUCH)) return;
        hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CHILL_TICKS, CHILL_LEVEL), p);
        if (hit.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, hit.getX(), hit.getY(0.6), hit.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
        }
    }
}
