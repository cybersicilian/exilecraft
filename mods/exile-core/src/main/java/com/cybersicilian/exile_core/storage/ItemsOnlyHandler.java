package com.cybersicilian.exile_core.storage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * An item handler that keeps the chest rule ({@link StorageRules#refusedInItemStorage}): it refuses placeable blocks
 * and passes everything else to {@code inner}. For stores that are items-only blocks in the world but whose handler
 * has no hook of its own, such as a chest or vault riding on a Create contraption (#73). Taking out is never refused.
 */
public record ItemsOnlyHandler(IItemHandlerModifiable inner) implements IItemHandlerModifiable {
    @Override public int getSlots() { return inner.getSlots(); }

    @Override public ItemStack getStackInSlot(int slot) { return inner.getStackInSlot(slot); }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return StorageRules.refusedInItemStorage(stack) ? stack : inner.insertItem(slot, stack, simulate);
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return inner.extractItem(slot, amount, simulate); }

    @Override public int getSlotLimit(int slot) { return inner.getSlotLimit(slot); }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !StorageRules.refusedInItemStorage(stack) && inner.isItemValid(slot, stack);
    }

    @Override public void setStackInSlot(int slot, ItemStack stack) { inner.setStackInSlot(slot, stack); }
}
