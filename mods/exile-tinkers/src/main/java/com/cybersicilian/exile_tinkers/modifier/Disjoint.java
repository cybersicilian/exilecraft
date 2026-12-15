package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Drawsteel's trait, Disjoint (the Hundredcar's drop, Act 7, docs/bosses/30-hundredcar.md § Drawsteel, #3078): a blow
 * on a foe's breakable part (a limb, a plate, a coupling, a crown petal) strikes that part half again as hard, and the
 * body takes no more. The modifier itself is data with no modules ({@code tinkering/modifiers/disjoint.json}): the
 * parts are Exile Frontier's, so Frontier asks which tools are Disjoint ({@link #on}, registered by
 * {@code compat/FrontierCompat}) and its parts do the rest. Not knightmetal's Valiant, Moonhorn's Unmoored,
 * Feathergold's Weighing or adamant's Hardbite.
 */
public final class Disjoint {
    public static final ModifierId DISJOINT = new ModifierId(ExileTinkers.id("disjoint"));

    private Disjoint() {
    }

    /** Whether {@code stack} is an unbroken tool with Disjoint. */
    public static boolean on(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, DISJOINT) > 0 && !ToolStack.from(stack).isBroken();
    }
}
