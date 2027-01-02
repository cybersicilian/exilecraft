package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedTableFace;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** An insertion lands in the far output table. Extraction always reads the local table. */
record ManifoldCargo(FormedMachine machine) implements IItemHandler {
    private FormedTableFace table() {
        return new FormedTableFace(() -> DimensionalManifold.stock(machine),
                stock -> DimensionalManifold.save(machine, stock), 4);
    }

    @Override public int getSlots() { return 4; }
    @Override public int getSlotLimit(int slot) { return 64; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slot >= 0 && slot < 4 && DimensionalManifold.partner(machine) != null;
    }

    @Override public ItemStack getStackInSlot(int slot) { return table().getStackInSlot(slot); }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        var far = DimensionalManifold.partner(machine);
        if (far == null || slot < 0 || slot >= 4 || stack.isEmpty()) return stack;
        var stock = DimensionalManifold.stock(far);
        int remaining = stock.lay(stack);
        if (!simulate && remaining < stack.getCount()) DimensionalManifold.save(far, stock);
        return stack.copyWithCount(remaining);
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return table().extractItem(slot, amount, simulate);
    }
}
