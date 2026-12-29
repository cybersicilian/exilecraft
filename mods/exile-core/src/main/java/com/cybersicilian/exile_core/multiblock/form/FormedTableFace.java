package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A {@link FormedStock}'s output table as an item face ({@link FormedItemFaces}, #2341): one slot a stack, that only
 * gives, so a funnel, chute or hopper takes what a machine made. {@code read} and {@code save} are the behaviour's own,
 * called each time, so a hand and a funnel never disagree. The lumber mill's {@code MillItems.Tables} has the same
 * shape and can move onto it.
 */
public record FormedTableFace(Supplier<Table> read, int slots) implements IItemHandler {
    /** Mutable stacks in an isolated snapshot and the one write that commits it. */
    public record Table(List<ItemStack> stacks, Runnable save) {}

    public FormedTableFace(Supplier<FormedStock> read, Consumer<FormedStock> save, int slots) {
        this(() -> {
            var stock = read.get();
            return new Table(stock.table(), () -> save.accept(stock));
        }, slots);
    }

    @Override public int getSlots() { return slots; }

    @Override
    public ItemStack getStackInSlot(int slot) {
        List<ItemStack> t = read.get().stacks();
        return slot >= 0 && slot < t.size() ? t.get(slot).copy() : ItemStack.EMPTY;
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) return ItemStack.EMPTY;
        Table s = read.get();
        List<ItemStack> t = s.stacks();
        if (slot < 0 || slot >= t.size()) return ItemStack.EMPTY;
        ItemStack held = t.get(slot);
        ItemStack out = held.copyWithCount(Math.min(amount, held.getCount()));
        if (simulate) return out;
        held.shrink(out.getCount());
        if (held.isEmpty()) t.remove(slot);
        s.save().run();
        return out;
    }

    @Override public int getSlotLimit(int slot) { return 64; }

    @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
}
