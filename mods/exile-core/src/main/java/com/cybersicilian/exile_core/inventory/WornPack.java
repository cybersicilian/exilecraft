package com.cybersicilian.exile_core.inventory;

import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The inventory menu's view of whatever pack is on the player's back right now, always {@link PackRows#MAX} slots
 * wide: slots past the worn pack hold nothing and take nothing. Each broadcast refreshes the handler once.
 * Outside a broadcast a different equipped stack takes effect immediately. Server side.
 */
final class WornPack implements IItemHandlerModifiable {
    private final Player wearer;
    private ItemStack worn = ItemStack.EMPTY;
    @Nullable private IItemHandlerModifiable open;
    private boolean reading;

    /** A vanilla menu broadcast reads every row, even the inactive slots. Resolve Curios once.
     * Clicks, writes and the next broadcast always resolve the currently equipped stack. */
    void broadcast(Runnable send) {
        if (reading) {
            send.run();
            return;
        }
        worn = BackSlot.get(wearer);
        open = PackRows.open(worn);
        reading = true;
        try {
            send.run();
        } finally {
            reading = false;
        }
    }

    int size() {
        if (!reading) refresh();
        return open == null ? 0 : Math.min(PackRows.MAX, open.getSlots());
    }

    WornPack(Player wearer) { this.wearer = wearer; }

    private void refresh() {
        ItemStack now = BackSlot.get(wearer);
        if (now != worn) {
            worn = now;
            open = PackRows.open(now);
        }
    }

    @Nullable
    private IItemHandlerModifiable pack(int slot) {
        return slot >= 0 && slot < size() ? open : null;
    }

    @Override
    public int getSlots() { return PackRows.MAX; }

    @Override
    public ItemStack getStackInSlot(int slot) {
        IItemHandlerModifiable p = pack(slot);
        return p == null ? ItemStack.EMPTY : p.getStackInSlot(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        reading = false;
        IItemHandlerModifiable p = pack(slot);
        if (p != null) p.setStackInSlot(slot, stack);
        else if (!stack.isEmpty()) wearer.getInventory().placeItemBackInInventory(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        reading = false;
        IItemHandlerModifiable p = pack(slot);
        return p == null ? stack : p.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        reading = false;
        IItemHandlerModifiable p = pack(slot);
        return p == null ? ItemStack.EMPTY : p.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        IItemHandlerModifiable p = pack(slot);
        return p == null ? 0 : p.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        IItemHandlerModifiable p = pack(slot);
        return p != null && p.isItemValid(slot, stack);
    }
}
