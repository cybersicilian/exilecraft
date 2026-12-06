package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Werewolf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The beast's own perks (#2421), all in beast shape only ({@link Werewolf#beast}: a full-moon night in the Overworld):
 * <ul>
 *   <li><b>Claws</b>: a bare-handed blow cuts like a blade, 5 more damage.</li>
 *   <li><b>Shrug It Off</b>: poison and bleeding run down three times as fast.</li>
 *   <li><b>Moonlit Mending</b>: under the open sky, a heart mends every two seconds.</li>
 *   <li><b>Undying Beast</b>: once a night, a killing blow leaves you standing on 1 health.</li>
 * </ul>
 */
public final class WerewolfPerks {
    public static final String CLAWS = "werewolf.claws", SHRUG_OFF = "werewolf.shrug_off",
            MOONLIT_MENDING = "werewolf.moonlit_mending", UNDYING_BEAST = "werewolf.undying_beast";
    static final float CLAW_DAMAGE = 5F, MEND = 2F;
    /** Shrug It Off: each second, two more seconds of a lasting harm wear off. */
    static final int SHRUG = 40;
    private static final String NIGHT_KEY = "exile_undying_night";

    private WerewolfPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WerewolfPerks::onHit);
        NeoForge.EVENT_BUS.addListener(WerewolfPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WerewolfPerks::onDeath);
    }

    /** Claws. Before the beast's own damage share, which multiplies it. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !p.getMainHandItem().isEmpty() || !Werewolf.beast(p) || !ExileSkills.has(p, CLAWS)) return;
        e.setAmount(e.getAmount() + CLAW_DAMAGE);
    }

    /** Shrug It Off and Moonlit Mending, once a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p) || !Werewolf.beast(p)) return;
        if (ExileSkills.has(p, SHRUG_OFF)) {
            List<MobEffectInstance> lasting = new ArrayList<>();
            for (MobEffectInstance fx : p.getActiveEffects()) if (shrugged(fx.getEffect())) lasting.add(fx);
            for (MobEffectInstance fx : lasting) {
                p.removeEffect(fx.getEffect());
                int left = fx.getDuration() - SHRUG;
                if (left > 0) p.addEffect(new MobEffectInstance(fx.getEffect(), left, fx.getAmplifier(), fx.isAmbient(), fx.isVisible(), fx.showIcon()));
            }
        }
        if (p.tickCount % 40 == 0 && p.getHealth() < p.getMaxHealth()
                && p.level().canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ())) && ExileSkills.has(p, MOONLIT_MENDING)) {
            p.heal(MEND);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.0), p.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
        }
    }

    /** Poison, and the Monster Expansion bleeding (any effect whose id ends in "bleeding"). */
    private static boolean shrugged(Holder<MobEffect> effect) {
        return effect.value() == MobEffects.POISON.value() || effect.unwrapKey().map(k -> k.location().getPath().endsWith("bleeding")).orElse(false);
    }

    /** Undying Beast. Before Last Legs' Not Today, so a beast keeps Not Today for its human days. */
    private static void onDeath(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !Werewolf.beast(p)
                || !ExileSkills.has(p, UNDYING_BEAST)) return;
        long night = p.level().getDayTime() / 24000L;
        var data = p.getPersistentData();
        if (data.contains(NIGHT_KEY) && data.getLong(NIGHT_KEY) == night) return;
        data.putLong(NIGHT_KEY, night);
        e.setCanceled(true);
        p.setHealth(1.0F);
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1.0F, 0.7F);
    }
}
