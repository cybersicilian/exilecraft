package com.cybersicilian.exile_core.storage.pouch;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * A parts pouch lying in a container slot, seen as storage of its own: what crafting from nearby storage, the nearby
 * panel and town stock read and take from ({@code StockpileService}). Each kind the pouch held when this view was made
 * is one slot, its whole count in it (so one slot can read more than a stack, as a crate's would not); one more,
 * empty slot takes small items in. Slots never shift while a caller walks them: a kind taken to nothing reads empty.
 * Every change writes a new pouch back into the host slot, so the container saves and syncs as for any other edit.
 */
public final class PouchHandler implements IItemHandler {
    private final IItemHandlerModifiable host;
    private final int slot;
    private final List<ItemStack> kinds;

    PouchHandler(IItemHandlerModifiable host, int slot) {
        this.host = host;
        this.slot = slot;
        this.kinds = PouchContents.kinds(contents());
    }

    private ItemStack pouch() {
        return host.getStackInSlot(slot);
    }

    private BundleContents contents() {
        return PouchContents.of(pouch());
    }

    /** Still a pouch in the same slot? A hopper or a hand may have moved it since this view was made. */
    private boolean live() {
        return pouch().getItem() instanceof PartsPouchItem;
    }

    private void write(BundleContents c) {
        ItemStack next = pouch().copy();
        next.set(DataComponents.BUNDLE_CONTENTS, c);
        host.setStackInSlot(slot, next);
    }

    @Override
    public int getSlots() {
        return kinds.size() + 1;
    }

    @Override
    public ItemStack getStackInSlot(int i) {
        if (i < 0 || i >= kinds.size() || !live()) return ItemStack.EMPTY;
        int n = PouchContents.countOf(contents(), kinds.get(i));
        return n == 0 ? ItemStack.EMPTY : kinds.get(i).copyWithCount(n);
    }

    /** Any slot takes any small item while there is room; where it lands inside the pouch is the pouch's business. */
    @Override
    public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !live()) return stack;
        BundleContents c = contents();
        int n = PouchContents.fits(c, stack);
        if (n == 0) return stack;
        if (!simulate) write(PouchContents.add(c, stack, n));
        return stack.copyWithCount(stack.getCount() - n);
    }

    @Override
    public ItemStack extractItem(int i, int amount, boolean simulate) {
        if (amount <= 0 || i < 0 || i >= kinds.size() || !live()) return ItemStack.EMPTY;
        ItemStack kind = kinds.get(i);
        BundleContents c = contents();
        int n = Math.min(amount, Math.min(PouchContents.countOf(c, kind), kind.getMaxStackSize()));
        if (n <= 0) return ItemStack.EMPTY;
        if (!simulate) write(PouchContents.remove(c, kind, n));
        return kind.copyWithCount(n);
    }

    @Override
    public int getSlotLimit(int i) {
        return PouchContents.CAPACITY;
    }

    @Override
    public boolean isItemValid(int i, ItemStack stack) {
        return PouchContents.accepts(stack);
    }
}
