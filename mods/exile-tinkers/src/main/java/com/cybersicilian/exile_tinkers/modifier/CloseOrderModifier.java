package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Close Order, the Broken Chord's Dissonant-only drop (#3454; docs/bosses/21-echoes.md § Resonance modes): its fight
 * is won by standing together on the count, and this keeps the lesson. While another player is within
 * {@link #REACH} blocks of the wearer, both take {@link #LESS} less damage. Its one role is to reward standing
 * together. One level, on a chestplate; two wearers do not add up.
 */
public final class CloseOrderModifier extends NoLevelsModifier {
    static final double REACH = 3.0;
    static final float LESS = 0.08F;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CloseOrderModifier::onIncomingDamage);
    }

    static boolean wears(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && ModifierUtil.getModifierLevel(chest, TinkersModifiers.CLOSE_ORDER) > 0;
    }

    /** What is left of a hit when someone in close order takes it. */
    static float taken(float amount, boolean inOrder) {
        return inOrder ? amount * (1.0F - LESS) : amount;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player hit) || hit.level().isClientSide) return;
        boolean mine = wears(hit);
        boolean inOrder = !hit.level().getEntitiesOfClass(Player.class, hit.getBoundingBox().inflate(REACH),
                p -> p != hit && p.isAlive() && !p.isSpectator() && p.distanceTo(hit) <= REACH && (mine || wears(p))).isEmpty();
        event.setAmount(taken(event.getAmount(), inOrder));
    }
}
