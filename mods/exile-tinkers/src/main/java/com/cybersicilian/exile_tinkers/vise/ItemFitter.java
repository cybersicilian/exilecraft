package com.cybersicilian.exile_tinkers.vise;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/**
 * Fitting one item into another held in the vise: a modifier into a gun's slots, an attachment onto a weapon. Each mod
 * whose items take fittings registers one ({@link Vise#register}); the vise asks the first that {@link #handles} the
 * clamped item and never needs to know which mod it is.
 */
public interface ItemFitter {
    /** Whether this fitter works on the item, so the vise will clamp it. */
    boolean handles(ItemStack held);

    /** Whether the fitting can go into the held item now (it is one, and there is room for it). */
    boolean fits(ItemStack held, ItemStack fitting);

    /** Seats one of the fitting in the held item (the caller removes it from wherever it was); false if it can't. */
    boolean seat(ItemStack held, ItemStack fitting, HolderLookup.Provider registries);

    /** Takes the last fitting seated out of the held item; empty when there is none. */
    ItemStack unseat(ItemStack held, HolderLookup.Provider registries);
}
