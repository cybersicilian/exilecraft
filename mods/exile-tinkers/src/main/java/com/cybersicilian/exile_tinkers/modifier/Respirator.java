package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The respirator (#935): a filter pad set in a Tinkers helmet at the worktable, so the mask is part of the helmet you
 * already wear (rule 6: the pack's gear is Tinkers). The helmet then counts as Exile Core's
 * {@code #exile_core:respirators}, which is what smoke, soot, ash air and sour rain ask about before they build lung
 * sickness ({@code exile/exposure/core.json}). It is the same seam lead lining uses ({@link LeadLining}); the modifier
 * itself is data ({@code tinkering/modifiers/respirator.json}, no modules) and the recipe is
 * {@code recipe/modifiers/respirator.json}: charcoal, the filter, packed between wool and leather.
 * Only the helmet counts: a filter over the face, not a lining.
 */
public final class Respirator {
    public static final ModifierId RESPIRATOR = new ModifierId(ExileTinkers.id("respirator"));

    private Respirator() {
    }

    public static void register() {
        SicknessSources.shielding(SicknessSources.RESPIRATORS, Respirator::wornBy);
    }

    /** Whether the helmet the player wears carries the filter. */
    public static boolean wornBy(ServerPlayer player) {
        return fitted(player.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static boolean fitted(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack)
                && ToolStack.from(stack).getModifierLevel(RESPIRATOR) > 0;
    }
}
