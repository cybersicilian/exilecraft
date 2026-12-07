package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.compat.GoggleSight;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Goggles on a Tinkers helmet (#2503, ledger {@code mechanic:creategoggles:tinkers_goggles}): a pair of Create's
 * engineer's goggles set into a helmet at the worktable, taking no slot, so the helmet reads machines as the goggles do
 * and a player needn't give up the helmet's armour to see them. The modifier is data
 * ({@code tinkering/modifiers/goggles.json}, no modules); this tells Core's {@link GoggleSight} who wears it.
 */
public final class GoggleLens {
    public static final ModifierId GOGGLES = new ModifierId(ExileTinkers.id("goggles"));

    private GoggleLens() {}

    public static void register() {
        GoggleSight.add(GoggleLens::wears);
    }

    /** Whether {@code player}'s helmet has the goggles set in. */
    static boolean wears(Player player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && ModifierUtil.getModifierLevel(head, GOGGLES) > 0;
    }
}
