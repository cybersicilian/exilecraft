package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.School;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The caster's body as Spellcraft sees it: the one Resonance bar (#383), school spell power and which school a held
 * focus belongs to. Iron's Spells owns all three in the pack, so {@code compat/irons} installs the real body with
 * {@link Spellcraft#body(SpellBody)}; every other adapter (Ars, fallen stars, alchemy's mana flasks) goes through this
 * interface and never names Iron's classes. Without Iron's the body is {@link #NONE}: no bar, power 1, no foci.
 */
public interface SpellBody {
    /** Resonance in the bar now. */
    float mana(ServerPlayer p);

    /** The bar's size. */
    float maxMana(ServerPlayer p);

    /** Adds (or, negative, spends) Resonance, clamped to the bar. */
    void addMana(ServerPlayer p, float delta);

    /** The caster's spell power for this school as a multiplier (1 is none): generic power times the school's. */
    double power(LivingEntity caster, School school);

    /** The schools a held item is a focus of; empty when it is none. */
    Set<School> focusSchools(ItemStack stack);

    SpellBody NONE = new SpellBody() {
        @Override public float mana(ServerPlayer p) { return 0; }
        @Override public float maxMana(ServerPlayer p) { return 0; }
        @Override public void addMana(ServerPlayer p, float delta) {}
        @Override public double power(LivingEntity caster, School school) { return 1; }
        @Override public Set<School> focusSchools(ItemStack stack) { return Set.of(); }
    };
}
