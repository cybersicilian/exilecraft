package com.cybersicilian.exile_legends.emporium;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A short hand lift, then death on the snap. No aggro, damage roll or second target. */
final class RhevSnap {
    static final byte RAISE_HAND = 81;
    static final int SNAP_TICK = 4;
    private record Gesture(RhevBoulEntity rhev, int deadline) {}
    private static final Map<ServerPlayer, Gesture> pending = new HashMap<>();

    private RhevSnap() {}

    static void install(IEventBus game) {
        game.addListener((ServerTickEvent.Post e) -> {
            if (pending.isEmpty()) return;
            int now = e.getServer().getTickCount();
            for (var entry : Map.copyOf(pending).entrySet()) {
                if (now >= entry.getValue().deadline()) finish(entry.getKey());
            }
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) finish(player);
        });
        game.addListener((ServerStoppedEvent e) -> pending.clear());
    }

    static void attempt(RhevBoulEntity rhev, ServerPlayer player) {
        if (rhev instanceof BoulDelegate || !rhev.isAlive() || !player.isAlive()
                || player.isSpectator() || player.getAbilities().instabuild || pending.containsKey(player)) return;
        if (!(rhev.level() instanceof ServerLevel shop)) return;
        pending.put(player, new Gesture(rhev, shop.getServer().getTickCount() + SNAP_TICK));
        shop.broadcastEntityEvent(rhev, RAISE_HAND);
    }

    private static void finish(ServerPlayer player) {
        Gesture gesture = pending.remove(player);
        if (gesture == null || !player.isAlive() || player.isRemoved()) return;
        RhevBoulEntity rhev = gesture.rhev();
        ServerLevel shop = (ServerLevel) rhev.level();
        var hand = rhev.position().add(-0.4, 0.83, 0.3);
        shop.sendParticles(ParticleTypes.CRIT, hand.x, hand.y, hand.z, 6, .03, .03, .03, .08);
        shop.playSound(player, hand.x, hand.y, hand.z, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.NEUTRAL, 1F, 1.25F);
        EmporiumVisits.struck(player);
        player.playNotifySound(SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.NEUTRAL, 1F, 1.25F);

        // ServerPlayer rejects even GENERIC_KILL damage during a dimension transfer. Record the
        // cause explicitly and run the normal death hooks, grave drops and death screen at the door.
        var kill = shop.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL);
        DamageSource source = new DamageSource(kill, rhev, rhev) {
            @Override public Component getLocalizedDeathMessage(LivingEntity dead) {
                return Component.translatable("death.exile_legends.rhev_snap", dead.getDisplayName(), rhev.getDisplayName());
            }
        };
        player.getCombatTracker().recordDamage(source, player.getHealth());
        player.setHealth(0);
        player.die(source);
    }
}
