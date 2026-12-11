package com.cybersicilian.terramity.registry;

import com.cybersicilian.terramity.Terramity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The port's status effects. Both are screen shake on whoever has them, drawn on the client
 * ({@code client/Shake}): {@code trembling} jolts up to ±0.05° × min(ticks left, 40) a tick and fades out (the
 * bosses' slams), {@code tremor} holds a light ±0.2° (the Ultra Sniffer's arena). Upstream turned the player's head
 * on the server; the client is where the camera is.
 */
public final class PortEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Terramity.MOD_ID);

    public static final DeferredHolder<MobEffect, MobEffect> TREMBLING = EFFECTS.register("trembling", Shaking::new);
    public static final DeferredHolder<MobEffect, MobEffect> TREMOR = EFFECTS.register("tremor", Shaking::new);
    /** The Trial Spire's curse: when it runs out a player loses half their health (see {@link Hexed}). */
    public static final DeferredHolder<MobEffect, MobEffect> HEXED = EFFECTS.register("hexed",
            () -> new Plain(MobEffectCategory.HARMFUL, 0xFF6666));
    /** Charged spikes: a zap of 2 every 10 ticks while it lasts. */
    public static final DeferredHolder<MobEffect, MobEffect> ELECTRIC_SHOCK = EFFECTS.register("electric_shock_effect",
            ElectricShock::new);

    private PortEffects() {}

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    /** Shakes every player in the box for {@code ticks}, hidden from the HUD as upstream's was. */
    public static void shakePlayers(LivingEntity source, AABB around, Holder<MobEffect> effect, int ticks) {
        source.level().getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, around, p -> !p.isSpectator())
                .forEach(p -> p.addEffect(new MobEffectInstance(effect, ticks, 0, true, false, false), source));
    }

    static final class Shaking extends MobEffect {
        Shaking() {
            super(MobEffectCategory.NEUTRAL, 0x000000);
        }
    }

    static final class Plain extends MobEffect {
        Plain(MobEffectCategory category, int colour) {
            super(category, colour);
        }
    }

    static final class ElectricShock extends MobEffect {
        ElectricShock() {
            super(MobEffectCategory.HARMFUL, 0xFFCC33);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel level) {
                level.playSound(null, entity.blockPosition(), PortSounds.get("electric_shock"),
                        net.minecraft.sounds.SoundSource.HOSTILE, 1F, 0.85F + entity.getRandom().nextFloat() * 0.3F);
                entity.hurt(PortDamage.of(level, PortDamage.ELECTRIC_SHOCK, null), 2F);
                entity.invulnerableTime = 4;
                level.sendParticles(PortParticles.Kind.electric_shock_particle.type(), entity.getX(), entity.getY(0.5),
                        entity.getZ(), 2, 0.2, 0.3, 0.2, 0.05);
            }
            return true;
        }
    }
}
