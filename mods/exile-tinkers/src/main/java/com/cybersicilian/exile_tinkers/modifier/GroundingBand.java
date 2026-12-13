package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.body.Grounding;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Grounding band (docs/bosses/18-arc-tyrant.md; #3453): a strap of Fulgurium and copper chain riveted into a piece
 * of armour, which carries current to the ground instead of through its wearer. One banded piece earths the wearer for
 * Exile Core's {@link Grounding}: a Strikefields sky strike fizzles on them, the Arc Tyrant's Live Water does half,
 * and its Charged Air never charges them. The modifier itself is data ({@code tinkering/modifiers/grounding_band.json},
 * no modules); the recipe is {@code recipe/modifiers/grounding_band.json}. Not compiled.
 */
public final class GroundingBand {
    public static final ModifierId GROUNDING_BAND = new ModifierId(ExileTinkers.id("grounding_band"));

    private GroundingBand() {
    }

    public static void register() {
        Grounding.source(GroundingBand::wornBy);
    }

    /** Whether any worn armour piece is banded. */
    public static boolean wornBy(ServerPlayer player) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && banded(player.getItemBySlot(slot))) return true;
        }
        return false;
    }

    public static boolean banded(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack)
                && ToolStack.from(stack).getModifierLevel(GROUNDING_BAND) > 0;
    }
}
