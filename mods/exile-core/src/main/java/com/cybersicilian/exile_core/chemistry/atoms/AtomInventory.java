package com.cybersicilian.exile_core.chemistry.atoms;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The sample reader is operated by hand. Automation can only feed the separator or take finished stock. */
final class AtomInventory extends ItemStackHandler {
    private final AtomMachine machine;

    AtomInventory(AtomMachine machine) {
        super(1);
        this.machine = machine;
    }

    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return machine.separates() && machine.accepts(stack);
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return machine.allowsTransfer() ? super.insertItem(slot, stack, simulate) : stack;
    }

    ItemStack feed(ItemStack stack) { return super.insertItem(0, stack, false); }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (machine.separates() || !machine.online() || !machine.allowsTransfer()) return ItemStack.EMPTY;
        return super.extractItem(slot, amount, simulate);
    }

    void finish(ItemStack result) {
        ItemStack current = getStackInSlot(0);
        setStackInSlot(0, current.isEmpty() ? result : current.copyWithCount(current.getCount() + 1));
    }

    @Override protected void onContentsChanged(int slot) { machine.setChanged(); }
}
