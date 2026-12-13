package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Lockspring, the Escapement's Dissonant-only drop (#3459; docs/bosses/16-escapement.md § Resonance modes): the
 * stopped moment, worn. Once every {@value #EVERY} ticks, a hit that would take more than two fifths of the wearer's
 * health is held for {@value #HOLD} ticks, a dial ticking over their head, and then lands at half. Its one role is to
 * hold a blow: Rewake undoes one and Cradling shares one; this one only buys the two seconds to answer it. The hit is
 * measured after armour (the damage that would land), and what lands later is exactly half of that: armour is not
 * counted twice. Set from its own modifier crystal, one level, on any armour piece. Not compiled.
 */
public final class LockspringModifier extends NoLevelsModifier {
    static final int EVERY = 1200, HOLD = 40, TICK = 10;
    static final float OVER = 0.4F, LANDS = 0.5F;
    private static final String NEXT = "exile_tinkers:lockspring_next";
    private static final String HELD = "exile_tinkers:lockspring_held";
    private static final String DUE = "exile_tinkers:lockspring_due";
    /** Set while a held hit lands, with what it lands for; server thread only. */
    private static float landing = -1.0F;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LockspringModifier::onDamage);
        NeoForge.EVENT_BUS.addListener(LockspringModifier::onPlayerTick);
    }

    /** Whether a hit of {@code damage} on someone with {@code max} health is one the spring holds. */
    static boolean holds(float damage, float max) {
        return damage > max * OVER;
    }

    /** What a held hit of {@code damage} lands for. */
    static float lands(float damage) {
        return damage * LANDS;
    }

    static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (landing >= 0.0F) { // the held hit itself: exactly what was kept, whatever the armour says
            event.setNewDamage(landing);
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float damage = event.getNewDamage();
        if (!holds(damage, p.getMaxHealth()) || !Worn.any(p, TinkersModifiers.LOCKSPRING)) return;
        long now = level.getGameTime();
        var data = p.getPersistentData();
        if (data.getLong(NEXT) > now || data.getFloat(HELD) > 0.0F) return;
        data.putLong(NEXT, now + EVERY);
        data.putFloat(HELD, lands(damage));
        data.putLong(DUE, now + HOLD);
        event.setNewDamage(0.0F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        var data = p.getPersistentData();
        float held = data.getFloat(HELD);
        if (held <= 0.0F) return;
        long left = data.getLong(DUE) - level.getGameTime();
        if (!p.isAlive()) {
            data.remove(HELD);
            return;
        }
        if (left > 0) { // the dial over their head: a hand that sweeps once round as the hold runs out
            double turn = (HOLD - left) / (double) HOLD * Math.PI * 2.0;
            double y = p.getY() + p.getBbHeight() + 0.6;
            level.sendParticles(ParticleTypes.WAX_OFF, p.getX() + Math.sin(turn) * 0.35, y, p.getZ() - Math.cos(turn) * 0.35,
                    1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), y, p.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            if (left % TICK == 0) {
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.COMPARATOR_CLICK, SoundSource.PLAYERS,
                        0.8F, 1.0F + (HOLD - left) / (float) HOLD * 0.6F);
            }
            return;
        }
        data.remove(HELD);
        data.remove(DUE);
        landing = held;
        try {
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().generic(), held);
        } finally {
            landing = -1.0F;
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
    }
}
