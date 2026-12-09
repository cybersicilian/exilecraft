package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The anchor on Tinkers boots (#2647, ledger {@code rocketnautics:copper_anchor_boots}): Cosmonautics' copper anchor
 * boots' one verb, keeping you on a ship's deck in zero g, set into the boots you already wear, so the Tinkers boots
 * keep their armour and modifiers (rule 9: the pack's gear is Tinkers). Cosmonautics' anchor code asks
 * {@code AnchorBootsItem.getWornItem} what the feet hold; {@code mixin/AnchorBootsMixin} answers with boots that carry
 * this modifier, so the pull toward the deck and Create's heavy-boots marker work unchanged. The modifier is data
 * ({@code tinkering/modifiers/anchor.json}, no modules), set at the worktable with the copper boots' own parts: two
 * copper ingots and a titanium-alloy plate.
 */
public final class AnchorBoots {
    public static final ModifierId ANCHOR = new ModifierId(ExileTinkers.id("anchor"));

    private AnchorBoots() {}

    /** The boots on {@code entity}'s feet when they carry the anchor, else empty. */
    public static ItemStack worn(LivingEntity entity) {
        ItemStack feet = entity.getItemBySlot(EquipmentSlot.FEET);
        return !feet.isEmpty() && ModifierUtil.getModifierLevel(feet, ANCHOR) > 0 ? feet : ItemStack.EMPTY;
    }
}
