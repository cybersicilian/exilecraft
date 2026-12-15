package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Encore, Vohr Ym Terat's Dissonant-only drop (#2069; docs/bosses/24-vohr-ym-terat.md § Resonance modes): a hit that
 * would kill the wearer is taken by their shadow instead, once every {@value #COOLDOWN} ticks. The death is cancelled
 * and they are left standing at {@value #LEFT} health while their shadow tears away where they stood. It answers a
 * blow, not the void: a death nobody dealt that goes through invulnerability (falling out of the world, {@code /kill})
 * is not taken. A boss's finisher is a blow, so it is (docs/bosses/finishers.md: anything that cancels the death still
 * saves them). One piece is enough and more add nothing. The modifier itself is data
 * ({@code tinkering/modifiers/encore.json}, no modules).
 */
public final class Encore {
    public static final ModifierId ENCORE = new ModifierId(ExileTinkers.id("encore"));
    /** Ticks between two deaths the shadow can take: a minute. */
    static final int COOLDOWN = 1200;
    /** The health the wearer is left standing at. */
    static final float LEFT = 2.0F;
    private static final String TAKEN_AT = "exile_tinkers:encore_at";

    private Encore() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Encore::onDeath);
    }

    static void onDeath(LivingDeathEvent event) {
        LivingEntity wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel level) || !takes(wearer, event.getSource())) return;
        event.setCanceled(true);
        wearer.getPersistentData().putLong(TAKEN_AT, level.getGameTime());
        wearer.setHealth(LEFT);
        wearer.invulnerableTime = 20; // the blow that was taken can't land twice
        level.sendParticles(ParticleTypes.SQUID_INK, wearer.getX(), wearer.getY(0.5), wearer.getZ(), 24,
                wearer.getBbWidth() / 2, wearer.getBbHeight() / 3, wearer.getBbWidth() / 2, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, wearer.getX(), wearer.getY() + 0.1, wearer.getZ(), 10,
                wearer.getBbWidth(), 0.05, wearer.getBbWidth(), 0.01);
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.SOUL_ESCAPE.value(),
                SoundSource.PLAYERS, 1.5F, 0.6F);
    }

    /** Whether the wearer's shadow takes this death: Encore worn, its minute passed, and a blow (not the void). */
    static boolean takes(LivingEntity wearer, DamageSource source) {
        if (!Worn.any(wearer, ENCORE) || !ready(wearer)) return false;
        return source.getEntity() != null || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Whether the minute since the shadow last took a death has passed. */
    static boolean ready(LivingEntity wearer) {
        if (!wearer.getPersistentData().contains(TAKEN_AT)) return true;
        return wearer.level().getGameTime() - wearer.getPersistentData().getLong(TAKEN_AT) >= COOLDOWN;
    }
}
