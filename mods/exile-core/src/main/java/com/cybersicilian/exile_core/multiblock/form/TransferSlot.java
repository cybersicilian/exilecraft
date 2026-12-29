package com.cybersicilian.exile_core.multiblock.form;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** A one-way transfer to a process, without inventing another inventory. */
public final class TransferSlot {
    private TransferSlot() {}

    @FunctionalInterface
    public interface Load {
        /** Receives a private stack. Shrink by the quantity accepted, even in simulation. */
        void move(ItemStack offered, boolean simulate);
    }

    /** An inlet consumes stock directly into the machine. Its contents cannot be pulled back out. */
    public static IItemHandler inlet(Predicate<ItemStack> accepts, Load load) {
        return new Slot() {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && !stack.isEmpty() && accepts.test(stack);
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!isItemValid(slot, stack)) return stack;
                var left = stack.copy();
                load.move(left, simulate);
                return left;
            }
        };
    }

    /** One completed unit. A preview must return a detached copy with the same components as an extraction. */
    public static IItemHandler unit(Function<Boolean, ItemStack> take) {
        return new Slot() {
            @Override public int getSlotLimit(int slot) { return slot == 0 ? 1 : 0; }
            @Override public ItemStack getStackInSlot(int slot) { return extractItem(slot, 1, true); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot == 0 && amount > 0 ? take.apply(simulate) : ItemStack.EMPTY;
            }
        };
    }

    private abstract static class Slot implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return slot == 0 ? 64 : 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    }
}
