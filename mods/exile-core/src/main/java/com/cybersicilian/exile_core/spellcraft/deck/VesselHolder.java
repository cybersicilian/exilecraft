package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import net.minecraft.world.item.ItemStack;

/**
 * An item that casts a deck (the test wand, Exile Tinkers' wand and staff): what it is, read from the stack. Lets code
 * that knows only Exile Core tell a wand from a staff and check a card against a vessel's slots (Channeling's perks, #2421).
 */
public interface VesselHolder {
    /** This vessel's casting stats; {@link Vessel.Stats#staff()} tells a staff. */
    Vessel.Stats stats(ItemStack stack);

    /** The vessel's stats when {@code stack} is one, else null. */
    static Vessel.Stats of(ItemStack stack) {
        return stack.getItem() instanceof VesselHolder v ? v.stats(stack) : null;
    }
}
