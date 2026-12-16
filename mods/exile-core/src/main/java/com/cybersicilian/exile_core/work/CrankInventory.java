package com.cybersicilian.exile_core.work;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A single feed slot and four output slots, in their existing automation and save order. */
public final class CrankInventory {
    private static final int SLOT_COUNT = 5;
    private static final int FEED = 0;
    private static final int FIRST_OUTPUT = 1;
    private static final int STACK_LIMIT = 64;
    private static final String ITEMS = "items";

    private final ItemStackHandler items;

    private final IItemHandler access = new IItemHandler() {
        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }

        // Preserve the capability's validity query independently of its insertion direction.
        @Override public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == FEED ? items.insertItem(FEED, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == FEED ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }
    };

    public CrankInventory(int batch, Predicate<ItemStack> accepts, IntConsumer changed) {
        items = new ItemStackHandler(SLOT_COUNT) {
            @Override protected void onContentsChanged(int slot) { changed.accept(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return slot != FEED || accepts.test(stack); }
            @Override public int getSlotLimit(int slot) { return slot == FEED ? batch : STACK_LIMIT; }
        };
    }

    public IItemHandler access() { return access; }

    public ItemStack input() { return items.getStackInSlot(FEED); }

    public ItemStack feed(ItemStack stack) { return items.insertItem(FEED, stack, false); }

    public void consumeInput() { items.extractItem(FEED, 1, false); }

    public Optional<ItemStack> firstOutput() {
        for (int slot = FIRST_OUTPUT; slot < SLOT_COUNT; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) return Optional.of(stack.copy());
        }
        return Optional.empty();
    }

    /** What lies in the tray, slot by slot (the stacks themselves: look, don't touch). */
    public List<ItemStack> outputs() {
        List<ItemStack> out = new ArrayList<>();
        for (int slot = FIRST_OUTPUT; slot < SLOT_COUNT; slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) out.add(items.getStackInSlot(slot));
        }
        return out;
    }

    public ItemStack take() {
        for (int slot = FIRST_OUTPUT; slot < SLOT_COUNT; slot++) {
            ItemStack stack = items.extractItem(slot, STACK_LIMIT, false);
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Simulate the whole batch together on a detached tray, including all byproducts. */
    public boolean canFit(List<ItemStack> outputs) {
        ItemStackHandler trial = new ItemStackHandler(SLOT_COUNT - FIRST_OUTPUT);
        for (int slot = FIRST_OUTPUT; slot < SLOT_COUNT; slot++) {
            trial.setStackInSlot(slot - FIRST_OUTPUT, items.getStackInSlot(slot).copy());
        }
        for (ItemStack output : outputs) {
            if (!ItemHandlerHelper.insertItemStacked(trial, output, false).isEmpty()) return false;
        }
        return true;
    }

    /** Real outputs follow tray slot order. The station owns any overflow spill. */
    public ItemStack storeOutput(ItemStack stack) {
        ItemStack left = stack;
        for (int slot = FIRST_OUTPUT; slot < SLOT_COUNT && !left.isEmpty(); slot++) {
            left = items.insertItem(slot, left, false);
        }
        return left;
    }

    public void spill(Consumer<ItemStack> drop) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            drop.accept(items.getStackInSlot(slot).copy());
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(ITEMS, items.serializeNBT(registries));
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains(ITEMS)) items.deserializeNBT(registries, tag.getCompound(ITEMS));
    }
}
