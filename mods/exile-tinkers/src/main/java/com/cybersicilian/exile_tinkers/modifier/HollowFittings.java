package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/** The armour slot is checked by the wearer. An ingredient, a display name or an item ID is not a fitting. */
public final class HollowFittings {
    public static final ModifierId SOLES = new ModifierId(ExileTinkers.id("tensium_soles"));
    public static final ModifierId LINING = new ModifierId(ExileTinkers.id("pyrrhium_lining"));

    private HollowFittings() {}

    public static boolean soles(ItemStack boots) {
        return !boots.isEmpty() && ModifierUtil.getModifierLevel(boots, SOLES) > 0;
    }

    public static boolean lined(ItemStack piece) {
        return !piece.isEmpty() && ModifierUtil.getModifierLevel(piece, LINING) > 0;
    }
}
