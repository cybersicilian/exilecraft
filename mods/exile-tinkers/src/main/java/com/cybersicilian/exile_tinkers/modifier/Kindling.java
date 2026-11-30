package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The bark binding's trait (#212): once a bark-bound tool breaks, the dry bark and haft burn as kindling. It is a
 * fuel burn time, so every fire that reads one takes it: a furnace, and Exile Core's campfires and kilns
 * ({@code fire/FuelTable}). The trait itself is data ({@code tinkering/modifiers/kindling.json}, no modules).
 */
public final class Kindling {
    public static final ModifierId KINDLING = new ModifierId(ExileTinkers.id("kindling"));
    /** Two sticks' worth. */
    public static final int BURN_TICKS = 200;

    private Kindling() {
    }

    public static void onBurnTime(FurnaceFuelBurnTimeEvent event) {
        if (burns(event.getItemStack())) {
            event.setBurnTime(BURN_TICKS);
        }
    }

    /** Whether the stack is a broken tool with the kindling trait. */
    public static boolean burns(ItemStack stack) {
        if (!(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        return tool.isBroken() && tool.getModifierLevel(KINDLING) > 0;
    }
}
