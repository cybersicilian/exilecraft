package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * The Hexed curse (specs/trial-spire.md §6). It does nothing while it lasts; when it ends, once, it lands: a player
 * loses half their health, any other mob takes 20 magic damage, and a {@code #terramity:hexsafe} mob (the Trial
 * Guardian) is instead pulled to the nearest player, which is what keeps the boss from sitting in its own blood.
 * Upstream could fire twice when the effect was re-applied; here it is only given when not already present.
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public final class Hexed {
    public static final TagKey<EntityType<?>> HEXSAFE = TagKey.create(Registries.ENTITY_TYPE, Terramity.id("hexsafe"));

    private Hexed() {}

    /** Hexes {@code target} for {@code ticks} unless it already carries the curse. */
    public static void hex(LivingEntity target, int ticks) {
        if (!target.hasEffect(PortEffects.HEXED)) target.addEffect(new MobEffectInstance(PortEffects.HEXED, ticks));
    }

    @SubscribeEvent
    static void expired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(PortEffects.HEXED)) land(event.getEntity());
    }

    @SubscribeEvent
    static void removed(MobEffectEvent.Remove event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(PortEffects.HEXED)) land(event.getEntity());
    }

    private static void land(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !entity.isAlive()) return;
        level.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 0.72, entity.getZ(), 25, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(PortParticles.Kind.stygian_particle.type(), entity.getX(), entity.getY() + 0.72, entity.getZ(),
                35, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, entity.blockPosition(), PortSounds.get("hexed"), SoundSource.PLAYERS, 2F, 1F);
        if (entity instanceof Player player) {
            if (player.isCreative()) return;
            player.hurt(level.damageSources().magic(), 0.01F);
            player.setHealth(player.getHealth() * 0.5F);
        } else if (entity.getType().is(HEXSAFE)) {
            pullToNearestPlayer(entity, 32);
        } else {
            entity.hurt(level.damageSources().magic(), 20F);
        }
    }

    /** Moves a hexsafe mob onto the nearest player within {@code radius}; nothing when none is near. */
    public static void pullToNearestPlayer(LivingEntity entity, double radius) {
        Player near = entity.level().getNearestPlayer(entity.getX(), entity.getY(), entity.getZ(), radius,
                p -> !((Player) p).isSpectator());
        if (near != null) entity.teleportTo(near.getX(), near.getY(), near.getZ());
    }
}
