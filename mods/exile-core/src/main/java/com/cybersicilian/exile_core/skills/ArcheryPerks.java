package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Archery's hit perks (#2421): Weak Spot (an arrow in the head is a critical hit) and Snare Arrows (what an arrow hits
 * is slowed). Both hang on the arrow's own hit, so they cost nothing between shots. The rest of the skill waits in
 * perk_status/deferred.json.
 */
public final class ArcheryPerks {
    public static final String WEAK_SPOT = "archery.weak_spot", SNARE_ARROWS = "archery.snare_arrows";
    /** A headshot's damage, as a share of the arrow's. */
    static final float HEADSHOT = 1.5F;
    /** How far below the eyes the head reaches, as a share of the body's height (a player's head is about this). */
    static final double HEAD_SHARE = 0.15;
    /** Snare Arrows: Slowness II for two seconds; a new hit renews it, it never stacks higher. */
    static final int SNARE_TICKS = 40, SNARE_LEVEL = 1;

    private ArcheryPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcheryPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(ArcheryPerks::onHurt);
    }

    /** The player who loosed the arrow behind {@code source}, or null when it is no arrow of a real player's. */
    private static ServerPlayer archer(DamageSource source) {
        if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident) return null;
        return source.getEntity() instanceof ServerPlayer p && NicheActs.real(p) ? p : null;
    }

    /** Weak Spot: an arrow that strikes at or above the eyes' line (less a little) lands in the head. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        ServerPlayer p = archer(e.getSource());
        LivingEntity target = e.getEntity();
        if (p == null || target == p || !ExileSkills.has(p, WEAK_SPOT)) return;
        AbstractArrow arrow = (AbstractArrow) e.getSource().getDirectEntity();
        double struck = arrow.getY() + arrow.getBbHeight() / 2;
        if (struck < target.getEyeY() - HEAD_SHARE * target.getBbHeight()) return;
        e.setAmount(e.getAmount() * HEADSHOT);
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY(), target.getZ(), 10, 0.2, 0.2, 0.2, 0.3);
            level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    /** Snare Arrows: once an arrow's damage has landed (not on a shield), its mark is slowed. */
    private static void onHurt(LivingDamageEvent.Post e) {
        ServerPlayer p = archer(e.getSource());
        if (p == null || e.getEntity() == p || e.getNewDamage() <= 0 || !ExileSkills.has(p, SNARE_ARROWS)) return;
        KnackPerks.caught(e.getEntity(),new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SNARE_TICKS, SNARE_LEVEL), p);
    }
}
