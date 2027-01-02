package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** A dock is a view of an existing sided capability. Keep the same indices so
 * an automation filter cannot start pointing at a different bin after refit.
 * The pinned controllers expose their complete inventory only on configured
 * item sides. Reject unknown slot shapes rather than guessing the new layout. */
record StagingSlots(IItemHandler source, boolean input, Layout layout) implements IItemHandler {
    enum Layout {
        // Mission tablet, 16 rocket pieces and then the 108-slot unloading hold.
        LAUNCH(17,125),
        SHIPYARD(12,20),
        FABRICATOR(9,12),
        // Star, cell and coil, followed by the five ejection positions.
        CHAMBER(3,8);

        final int feed, total;
        Layout(int feed,int total) { this.feed=feed; this.total=total; }
    }

    @Override public int getSlots() {
        return source.getSlots()==layout.total ? layout.total : 0;
    }

    private boolean exposed(int slot) {
        if (slot<0 || slot>=getSlots()) return false;
        if (input) return slot<layout.feed;
        if (layout==Layout.LAUNCH) return false;
        if (slot>=layout.feed) return true;
        // A spent star carrier and a charged containment cell return through
        // their original positions. Let the native port decide when each is ready.
        return layout==Layout.CHAMBER && slot<2 && !source.extractItem(slot,1,true).isEmpty();
    }

    @Override public ItemStack getStackInSlot(int slot) {
        return exposed(slot) ? source.getStackInSlot(slot).copy() : ItemStack.EMPTY;
    }
    @Override public int getSlotLimit(int slot) { return exposed(slot) ? source.getSlotLimit(slot) : 0; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return input && exposed(slot) && !stack.isEmpty() && source.isItemValid(slot,stack);
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return isItemValid(slot,stack) ? source.insertItem(slot,stack,simulate) : stack;
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return !input && amount>0 && exposed(slot) ? source.extractItem(slot,amount,simulate) : ItemStack.EMPTY;
    }
}
