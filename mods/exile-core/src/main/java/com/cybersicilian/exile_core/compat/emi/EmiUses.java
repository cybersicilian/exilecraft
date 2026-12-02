package com.cybersicilian.exile_core.compat.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Opens the recipe viewer on what an item is used for; does nothing without EMI. */
public final class EmiUses {
    private EmiUses() {}

    public static boolean here() { return ModList.get().isLoaded("emi"); }

    public static void show(ItemStack stack) {
        if (here()) Emi.show(stack);
    }

    /** Apart, so asking whether EMI is here never loads its classes. */
    private static final class Emi {
        static void show(ItemStack stack) { EmiApi.displayUses(EmiStack.of(stack)); }
    }
}
