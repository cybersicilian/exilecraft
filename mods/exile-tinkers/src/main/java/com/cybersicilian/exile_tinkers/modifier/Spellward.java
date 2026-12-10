package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Spellward, the Robe prefab's born trait (Immersive Armors' robe set, the caster's armour; DESIGN-CALLS gear call 10,
 * #3019): each piece takes about a tenth off magic damage (data, {@code tinkering/modifiers/spellward.json}, Tinkers'
 * magic protection), and a creature that strikes the wearer by its own hand catches fire for
 * {@link #FIRE_SECONDS_PER_PIECE} seconds a piece. Arrows and spells don't light their shooter.
 */
public final class Spellward {
    public static final ModifierId SPELLWARD = new ModifierId(ExileTinkers.id("spellward"));
    /** Seconds an attacker burns per spellward piece the wearer has on. */
    static final int FIRE_SECONDS_PER_PIECE = 2;

    private Spellward() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Spellward::onIncomingDamage);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity wearer = event.getEntity();
        DamageSource source = event.getSource();
        if (wearer.level().isClientSide() || !(source.getEntity() instanceof LivingEntity attacker)
                || source.getDirectEntity() != attacker || attacker == wearer || attacker.fireImmune()) return;
        int pieces = Worn.pieces(wearer, SPELLWARD);
        if (pieces > 0) {
            attacker.igniteForSeconds(FIRE_SECONDS_PER_PIECE * pieces);
        }
    }
}
