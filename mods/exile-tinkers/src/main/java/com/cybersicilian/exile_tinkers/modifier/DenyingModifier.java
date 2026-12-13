package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Tithebone's trait, Denying (the Wither's drop, Act 7, docs/bosses/10-wither.md § Drops; #3455): the ribs of the
 * thing that takes its tithe. Whatever strikes the wearer cannot heal for {@value #DENY_TICKS} ticks: its
 * regeneration, potions, lifesteal and mending stop. It is the worn half of what Gravewax's Hush does with a blow:
 * Hush is the striker's and stops one foe, Denying is the one who is struck and stops everything that reaches them.
 * Armour only (plating and maille); a hit from range counts for whoever loosed it.
 */
public final class DenyingModifier extends NoLevelsModifier {
    static final int DENY_TICKS = 60;
    private static final String UNTIL = "exile_tinkers:denied_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DenyingModifier::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(DenyingModifier::onHeal);
    }

    /** {@code striker} cannot heal for {@link #DENY_TICKS} ticks from now. */
    static void deny(LivingEntity striker) {
        striker.getPersistentData().putLong(UNTIL, striker.level().getGameTime() + DENY_TICKS);
    }

    static boolean denied(LivingEntity striker) {
        return striker.getPersistentData().getLong(UNTIL) > striker.level().getGameTime();
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity struck = event.getEntity();
        if (struck.level().isClientSide || event.getAmount() <= 0.0F) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity striker) || striker == struck) return;
        if (Worn.any(struck, TinkersModifiers.DENYING)) deny(striker);
    }

    static void onHeal(LivingHealEvent event) {
        LivingEntity healed = event.getEntity();
        if (!healed.level().isClientSide && denied(healed)) event.setCanceled(true);
    }
}
