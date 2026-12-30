package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Rogue's thrown finishers (Throwing, #1446, #2421). Stealth Strike: a thrown hit landed at full Stealth spends the
 * meter ({@link Stealth#spend}) and deals {@link #MULTIPLIER} times its damage. Vanish requires death from
 * that very hit, even if a second attacker hits the victim in the same tick.
 */
final class StealthStrike {
    static final float MULTIPLIER = 2.0f;
    private static final Map<DamageSource, java.util.UUID> STRUCK = new WeakHashMap<>();

    private StealthStrike() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(StealthStrike::onHit);
        NeoForge.EVENT_BUS.addListener(StealthStrike::onDeath);
    }

    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        if (e.getAmount() <= 0 || CombatEvents.skillFor(e.getSource(), p) != Skill.THROWING || !Stealth.spend(p)) return;
        e.setAmount(e.getAmount() * MULTIPLIER);
        LivingEntity target = e.getEntity();
        STRUCK.put(e.getSource(), target.getUUID());
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.7f);
        }
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!e.getEntity().getUUID().equals(STRUCK.remove(e.getSource()))) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && Stealth.vanish(p)) {
            p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(0.5), p.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        }
    }
}
