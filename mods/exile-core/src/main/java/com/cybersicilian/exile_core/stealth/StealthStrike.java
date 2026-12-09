package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Rogue's thrown finishers (Throwing, #1446, #2421). Stealth Strike: a thrown hit landed at full Stealth spends the
 * meter ({@link Stealth#spend}) and deals {@link #MULTIPLIER} times its damage. Vanish: a target that dies within
 * {@link #KILL_WINDOW} ticks of a stealth strike hides its thrower and refills Stealth ({@link Stealth#vanish}).
 */
final class StealthStrike {
    static final float MULTIPLIER = 2.0f;
    /** Ticks after a stealth strike in which the target's death counts as its kill (bleeds and burns after it don't). */
    static final int KILL_WINDOW = 10;

    private record Struck(UUID thrower, long at) {}

    private static final Map<UUID, Struck> STRUCK = new ConcurrentHashMap<>();

    private StealthStrike() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(StealthStrike::onHit);
        NeoForge.EVENT_BUS.addListener(StealthStrike::onDeath);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STRUCK.values().removeIf(s -> s.thrower().equals(e.getEntity().getUUID())));
    }

    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        if (CombatEvents.skillFor(e.getSource(), p) != Skill.THROWING || !Stealth.spend(p)) return;
        e.setAmount(e.getAmount() * MULTIPLIER);
        LivingEntity target = e.getEntity();
        STRUCK.put(target.getUUID(), new Struck(p.getUUID(), target.level().getGameTime()));
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.7f);
        }
    }

    private static void onDeath(LivingDeathEvent e) {
        Struck s = STRUCK.remove(e.getEntity().getUUID());
        if (s == null || e.getEntity().level().getGameTime() - s.at() > KILL_WINDOW) return;
        if (e.getEntity().level().getServer() == null) return;
        ServerPlayer p = e.getEntity().level().getServer().getPlayerList().getPlayer(s.thrower());
        if (p != null && Stealth.vanish(p)) {
            p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(0.5), p.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        }
    }
}
