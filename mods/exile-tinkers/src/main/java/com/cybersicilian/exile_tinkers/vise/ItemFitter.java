package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile.rules.Skill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Fitting one item into another held in the vise: a modifier into a gun's slots, an attachment onto a weapon, a gem
 * into a socket. Each mod whose items take fittings registers one ({@link Vise#register}); the vise asks the first
 * that {@link #fits} the laid item (and, to take one out, each that {@link #handles} the clamped item in turn) and never
 * needs to know which mod it is. The smith is passed in for the registries, their skill and their inventory.
 */
public interface ItemFitter {
    /** Whether this fitter works on the item, so the vise will clamp it. */
    boolean handles(ItemStack held);

    /** Whether the fitting can go into the held item now (it is one, and there is room for it). */
    boolean fits(ItemStack held, ItemStack fitting);

    /** Seats one of the fitting in the held item (the caller removes it from wherever it was); false if it can't. */
    boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith);

    /**
     * Seats the fitting and gives what the jaws hold afterwards: by default the held item, changed in place by
     * {@link #seat}; a fitter whose work turns the item into another (an enchanted book read into crystals) returns
     * that, or {@link ItemStack#EMPTY} when nothing is left in the jaws. Empty when it can't be done.
     */
    default java.util.Optional<ItemStack> seatInto(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        return seat(held, fitting, smith) ? java.util.Optional.of(held) : java.util.Optional.empty();
    }

    /** Takes the last fitting seated out of the held item (or what is left of it); empty when there is none. */
    ItemStack unseat(ItemStack held, ServerPlayer smith);

    /** The skill a fitting seated by this fitter trains. */
    default Skill skill() {
        return Skill.SMITHING;
    }
}
