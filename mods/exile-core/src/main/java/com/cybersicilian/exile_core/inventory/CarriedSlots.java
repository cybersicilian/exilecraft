package com.cybersicilian.exile_core.inventory;

import java.util.List;
import net.minecraft.world.inventory.Slot;

/**
 * A personal inventory (ordinary or worn pack). Only implement this on a menu with no world storage.
 * CutGear uses that boundary to leave already equipped items alone when a player opens their inventory.
 * The recipe sources are the player's own rows, hotbar and worn pack contents.
 */
public interface CarriedSlots {
    List<Slot> carriedSlots();
}
