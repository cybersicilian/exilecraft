package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.api.sigil.SigilEffect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.EffectCures;

/**
 * The Sigil of Cleansing's held toggle (Animus' Remedium, borrowed, #874): while it is switched on, every {@code every}
 * ticks it lifts the harmful effects on its holder that milk would cure (an effect that opts out of milk, such as a
 * disease or a curse, stays). Each lift shows: a chime and a puff of swirl at the holder. The upkeep is the sigil
 * type's {@code lp_cost_active}, paid from Iron's bar ({@link SigilBodyBar}).
 */
public record CleansingSigilEffect(int every) implements SigilEffect {
    public static final MapCodec<CleansingSigilEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 1200).optionalFieldOf("every", 20).forGetter(CleansingSigilEffect::every)
    ).apply(i, CleansingSigilEffect::new));

    @Override
    public MapCodec<? extends SigilEffect> codec() { return CODEC; }

    @Override
    public boolean isToggleable() { return true; }

    @Override
    public void activeTick(Level level, Player player, ItemStack stack, int slot, boolean selected) {
        if (player.tickCount % every == 0 && cleanse(player) > 0 && level instanceof ServerLevel sl) {
            sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.4f);
            sl.sendParticles(ParticleTypes.EFFECT, player.getX(), player.getY(1.0), player.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** Lifts every harmful, milk-curable effect from {@code e}; how many went. */
    public static int cleanse(LivingEntity e) {
        List<MobEffectInstance> harmful = e.getActiveEffects().stream()
                .filter(x -> x.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                .filter(x -> x.getCures().contains(EffectCures.MILK))
                .toList();
        for (MobEffectInstance x : harmful) e.removeEffect(x.getEffect());
        return harmful.size();
    }
}
