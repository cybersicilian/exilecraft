package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * A tinted lens set in a Tinkers helmet (#3454): Exile Frontier's Tinted Lens at the worktable, taking no slot, as the
 * goggles do ({@link GoggleLens}). The helmet's wearer is not washed white by the Prism Choir's Flare and shakes the
 * Hollow Star's dazzle in a third of the time. The modifier is data ({@code tinkering/modifiers/tinted.json}, no
 * modules); Frontier asks who wears it through {@code compat/FrontierCompat}.
 */
public final class TintedLens {
    public static final ModifierId TINTED = new ModifierId(ExileTinkers.id("tinted"));

    private TintedLens() {}

    /** Whether {@code player}'s helmet has the lens set in. */
    public static boolean wears(Player player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && ModifierUtil.getModifierLevel(head, TINTED) > 0;
    }
}
