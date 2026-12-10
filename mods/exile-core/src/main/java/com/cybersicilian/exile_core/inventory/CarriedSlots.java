package com.cybersicilian.exile_core.inventory;

import java.util.List;
import net.minecraft.world.inventory.Slot;

/** A menu that names the slots of what you carry (your own rows, the hotbar, a worn pack's), for a recipe to be laid out from. */
public interface CarriedSlots {
    List<Slot> carriedSlots();
}
