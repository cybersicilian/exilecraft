package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The six stains that are Exile mob effects (Chilled and Burning are vanilla's freeze and fire meters). They do
 * nothing on their own: they're what {@link Stains} reads when a hit lands.
 */
public final class StainEffects {
    private StainEffects() {}

    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ExileCore.MODID);

    private static final Map<Stain, DeferredHolder<MobEffect, MobEffect>> BY_STAIN = new EnumMap<>(Stain.class);

    static {
        reg(Stain.WET, MobEffectCategory.NEUTRAL, 0x3F76E4);
        reg(Stain.OILED, MobEffectCategory.HARMFUL, 0x3B3024);
        reg(Stain.SHOCKED, MobEffectCategory.HARMFUL, 0xE8E36B);
        reg(Stain.BLOODY, MobEffectCategory.HARMFUL, 0x8A1414);
        reg(Stain.HALLOWED, MobEffectCategory.NEUTRAL, 0xF5E7A1);
        reg(Stain.CURSED, MobEffectCategory.HARMFUL, 0x3A2150);
    }

    private static void reg(Stain s, MobEffectCategory cat, int colour) {
        BY_STAIN.put(s, EFFECTS.register(s.name().toLowerCase(java.util.Locale.ROOT), () -> new StainEffect(cat, colour)));
    }

    /** The mob effect for a stain, or empty for the two vanilla tracks. */
    public static Optional<Holder<MobEffect>> of(Stain s) {
        return Optional.ofNullable(BY_STAIN.get(s)).map(h -> h);
    }

    /** MobEffect's constructor is protected. */
    static final class StainEffect extends MobEffect {
        StainEffect(MobEffectCategory cat, int colour) { super(cat, colour); }
    }
}
