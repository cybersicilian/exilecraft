package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Taking it and handing it on (#2421):
 * <ul>
 *   <li><b>Resilience's Still Standing</b>: the first hit in a fight that takes you under a quarter of your health
 *       throws back every foe within 3 blocks (once a minute).</li>
 *   <li><b>Rotproof's Pass It On</b>: while you wither, your next hit hands the withering to the foe.</li>
 *   <li><b>Sprinting's Relay</b>: an ally you sprint past runs as fast as you for ten seconds.</li>
 *   <li><b>Riding's Ride Down</b>: a mount at a gallop tramples the small foes (under 1.2 blocks tall) it runs into.</li>
 * </ul>
 */
public final class BruntPerks {
    public static final String STILL_STANDING = "resilience.still_standing", PASS_IT_ON = "rotproof.pass_it_on",
            RELAY = "sprinting.relay", RIDE_DOWN = "riding.ride_down";
    static final float LOW = 0.25F, TRAMPLE = 4F;
    static final double THROW_RANGE = 3, RELAY_RANGE = 2, SMALL = 1.2, GALLOP = 0.35;
    static final int RELAY_TICKS = 200, RELAY_EVERY = 100;

    private BruntPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BruntPerks::onHit);
        ServerPerkTicks.add(BruntPerks::onTick);
    }

    /** Still Standing: read after the hit lands, after armour and resistances have cut it. */
    static boolean crossed(float previous, float current, float line) {
        return previous >= line && current < line && current > 0;
    }

    static void taken(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source, float previous, float current) {
        float line = p.getMaxHealth() * LOW;
        if (!crossed(previous, current, line) || !ExileSkills.has(p, STILL_STANDING)
                || !(source.getEntity() instanceof LivingEntity || HornPerks.fighting(p))
                || !FightUses.spend(p, STILL_STANDING)) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(THROW_RANGE), m -> m instanceof Enemy && m.isAlive())) {
            m.knockback(1.5, p.getX() - m.getX(), p.getZ() - m.getZ());
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
        p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY(0.5), p.getZ(), 6, 1.2, 0.2, 1.2, 0);
    }

    /** Pass It On. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || e.getEntity() == p || !NicheActs.real(p)) return;
        MobEffectInstance wither = p.getEffect(MobEffects.WITHER);
        if (wither == null || !ExileSkills.has(p, PASS_IT_ON)) return;
        LivingEntity foe = e.getEntity();
        p.removeEffect(MobEffects.WITHER);
        if (!foe.getType().is(Tags.EntityTypes.BOSSES)) {
            foe.addEffect(new MobEffectInstance(MobEffects.WITHER, wither.getDuration(), wither.getAmplifier()), p);
        }
    }

    /** Relay and Ride Down: twice a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !NicheActs.real(p)) return;
        if (p.isSprinting() && ExileSkills.has(p, RELAY)) {
            for (Player ally : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(RELAY_RANGE), a -> a != p && a.isAlive())) {
                if (ally instanceof ServerPlayer sp && NicheActs.rationed(sp, "relay", RELAY_EVERY)) {
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RELAY_TICKS, 1), p);
                }
            }
        }
        if (p.getVehicle() instanceof AbstractHorse mount && mount.getDeltaMovement().horizontalDistance() >= GALLOP
                && ExileSkills.has(p, RIDE_DOWN)) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, mount.getBoundingBox().inflate(0.4),
                    m -> m instanceof Enemy && m.isAlive() && m.getBbHeight() < SMALL && !m.getType().is(Tags.EntityTypes.BOSSES))) {
                m.hurt(p.damageSources().mobAttack(mount), TRAMPLE);
                m.knockback(0.8, mount.getX() - m.getX(), mount.getZ() - m.getZ());
            }
        }
    }
}
