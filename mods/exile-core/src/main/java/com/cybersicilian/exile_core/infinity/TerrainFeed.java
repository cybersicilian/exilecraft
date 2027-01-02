package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/** One independently addressable buffer per material. A blocked bucket return stalls planting only. */
record TerrainFeed(FormedMachine machine) implements IItemHandler {
    private static final List<Item> ITEMS = List.of(Items.WHEAT_SEEDS, Items.BONE_MEAL, Items.WATER_BUCKET,
            Items.OAK_SAPLING, Items.BUCKET, Items.GRAVEL);
    private static final int RETURN = 4;

    private String key(int slot) { return "terrain" + slot; }

    @Override public int getSlots() { return ITEMS.size(); }
    @Override public int getSlotLimit(int slot) { return ITEMS.get(slot).getDefaultMaxStackSize(); }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        if (machine.definition().equals(InfiniteSeam.ID) && slot != 5) return false;
        return slot != RETURN && stack.is(ITEMS.get(slot)) && stack.getComponentsPatch().isEmpty();
    }

    @Override public ItemStack getStackInSlot(int slot) {
        return new ItemStack(ITEMS.get(slot), Math.clamp(machine.data().getInt(key(slot)), 0, getSlotLimit(slot)));
    }

    private void set(int slot, int amount) {
        if (amount == 0) machine.data().remove(key(slot));
        else machine.data().putInt(key(slot), amount);
        machine.changed();
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        int count = getStackInSlot(slot).getCount();
        int moved = Math.min(stack.getCount(), getSlotLimit(slot) - count);
        if (moved > 0 && !simulate) set(slot, count + moved);
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != RETURN || amount <= 0) return ItemStack.EMPTY;
        var stack = getStackInSlot(slot);
        int take = Math.min(amount, stack.getCount());
        if (take > 0 && !simulate) set(slot, stack.getCount() - take);
        return stack.copyWithCount(take);
    }

    boolean ready(boolean tree) {
        return !getStackInSlot(0).isEmpty() && !getStackInSlot(1).isEmpty() && !getStackInSlot(2).isEmpty()
                && (!tree || !getStackInSlot(3).isEmpty()) && getStackInSlot(RETURN).getCount() < getSlotLimit(RETURN);
    }

    void consume(boolean tree) {
        for (int i = 0; i < (tree ? 4 : 3); i++) set(i, getStackInSlot(i).getCount() - 1);
        set(RETURN, getStackInSlot(RETURN).getCount() + 1);
    }

    void consumeRock(int amount) { set(5, getStackInSlot(5).getCount() - amount); }

    void release() {
        for (int slot = 0; slot < getSlots(); slot++) {
            var stack = getStackInSlot(slot);
            machine.data().remove(key(slot));
            if (!stack.isEmpty()) Block.popResource(machine.level(), machine.controllerPos().above(), stack);
        }
    }
}
