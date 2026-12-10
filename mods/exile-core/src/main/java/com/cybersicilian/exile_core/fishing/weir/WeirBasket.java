package com.cybersicilian.exile_core.fishing.weir;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * A fish weir's trap basket (#2354): the catch waiting to be lifted out, at most {@link #SLOTS} stacks. Kept in the
 * formed machine's data under {@value #TAG}. Fish keep their own stamps here; a basket in the river is no larder.
 */
final class WeirBasket {
    static final String TAG = "basket";
    /** Stacks the basket holds before the weir stops trapping. */
    static final int SLOTS = 9;

    private final List<ItemStack> stacks = new ArrayList<>();

    static WeirBasket read(CompoundTag data, HolderLookup.Provider registries) {
        WeirBasket b = new WeirBasket();
        for (Tag t : data.getList(TAG, Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(registries, (CompoundTag) t);
            if (!s.isEmpty()) b.stacks.add(s);
        }
        return b;
    }

    void write(CompoundTag data, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack s : stacks) if (!s.isEmpty()) list.add(s.save(registries));
        data.put(TAG, list);
    }

    List<ItemStack> stacks() { return stacks; }

    boolean isEmpty() { return stacks.isEmpty(); }

    boolean full() { return stacks.size() >= SLOTS; }

    int items() {
        int n = 0;
        for (ItemStack s : stacks) n += s.getCount();
        return n;
    }

    /** Puts a catch in, onto a like stack first; what doesn't fit is lost back to the river. Returns how many went in. */
    int add(ItemStack caught) {
        ItemStack rest = caught.copy();
        int before = rest.getCount();
        for (ItemStack s : stacks) {
            if (rest.isEmpty()) break;
            if (!ItemStack.isSameItemSameComponents(s, rest)) continue;
            int move = Math.min(rest.getCount(), s.getMaxStackSize() - s.getCount());
            s.grow(move);
            rest.shrink(move);
        }
        if (!rest.isEmpty() && !full()) {
            stacks.add(rest.copy());
            rest.setCount(0);
        }
        return before - rest.getCount();
    }

    /** Lifts out one stack by index, or every stack ({@code index} negative). */
    List<ItemStack> lift(int index) {
        if (index < 0) {
            List<ItemStack> all = new ArrayList<>(stacks);
            stacks.clear();
            return all;
        }
        if (index >= stacks.size()) return List.of();
        return List.of(stacks.remove(index));
    }
}
