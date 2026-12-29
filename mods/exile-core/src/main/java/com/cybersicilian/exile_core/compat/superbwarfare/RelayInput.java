package com.cybersicilian.exile_core.compat.superbwarfare;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Only a battery that can supply FE belongs in the station's left slot. */
public final class RelayInput extends Slot {
    public RelayInput(Container inventory, int index, int x, int y) {
        super(inventory, index, x, y);
    }

    public static boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var battery = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return battery != null && battery.canExtract();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return accepts(stack) && super.mayPlace(stack);
    }
}
