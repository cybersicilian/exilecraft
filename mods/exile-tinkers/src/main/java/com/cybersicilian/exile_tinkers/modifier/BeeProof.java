package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Bee-proof (#935): silk mesh sewn over a Tinkers armour piece and sealed with beeswax, so the apiarist's suit is the
 * armour you already wear (rule 6; Complicated Bees' own {@code apiarist_*} set is cut to this, nature.csv). Complicated
 * Bees leaves a player out of a queen's territory effects only when all four armour slots hold its own suit
 * ({@code BeeEffect.hasApiaristArmorEquipped}, 3.6.2), so the rule here is the same: every piece meshed, or the bees
 * find the gap. {@code mixin/BeeProofMixin} answers that test for a meshed set. The modifier itself is data
 * ({@code tinkering/modifiers/bee_proof.json}, no modules) and the recipe is {@code recipe/modifiers/bee_proof.json}.
 */
public final class BeeProof {
    public static final ModifierId BEE_PROOF = new ModifierId(ExileTinkers.id("bee_proof"));

    private static final EquipmentSlot[] SUIT =
            {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private BeeProof() {
    }

    /** Whether every armour piece the player wears is meshed: the whole suit, as Complicated Bees asks of its own. */
    public static boolean suited(Player player) {
        for (EquipmentSlot slot : SUIT) {
            if (!meshed(player.getItemBySlot(slot))) return false;
        }
        return true;
    }

    public static boolean meshed(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack)
                && ToolStack.from(stack).getModifierLevel(BEE_PROOF) > 0;
    }
}
