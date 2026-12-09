package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * A formed machine's stock of work (#2332), kept in its data under a tag of the behaviour's choosing: an input bed of
 * one kind of item, as a count, and an output table of up to {@code slots} stacks of anything. The lumber mill's deck
 * and sorting table use it; the stoneworks yard's {@code YardStore} is the same shape and can move onto it.
 */
public final class FormedStock {
    private final int slots;
    private ItemStack kind = ItemStack.EMPTY;
    private int count;
    private final List<ItemStack> table = new ArrayList<>();

    private FormedStock(int slots) {
        this.slots = slots;
    }

    public static FormedStock empty(int slots) {
        return new FormedStock(slots);
    }

    public static FormedStock read(CompoundTag data, String tag, int slots, HolderLookup.Provider registries) {
        FormedStock s = new FormedStock(slots);
        CompoundTag t = data.getCompound(tag);
        s.kind = ItemStack.parseOptional(registries, t.getCompound("kind"));
        s.count = s.kind.isEmpty() ? 0 : Math.max(0, t.getInt("count"));
        for (Tag e : t.getList("table", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) e);
            if (!stack.isEmpty() && s.table.size() < slots) s.table.add(stack);
        }
        return s;
    }

    public void write(CompoundTag data, String tag, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        if (!kind.isEmpty()) t.put("kind", kind.save(registries));
        t.putInt("count", count);
        ListTag list = new ListTag();
        for (ItemStack s : table) if (!s.isEmpty()) list.add(s.save(registries));
        t.put("table", list);
        data.put(tag, t);
    }

    public ItemStack kind() { return kind; }

    public int count() { return count; }

    public int slots() { return slots; }

    public List<ItemStack> table() { return table; }

    /** Items on the table, all stacks together. */
    public int made() {
        int n = 0;
        for (ItemStack s : table) n += s.getCount();
        return n;
    }

    /** Whether the bed takes {@code stack} now: anything when empty, else only its kind. */
    public boolean bedTakes(ItemStack stack) {
        return !stack.isEmpty() && (kind.isEmpty() || ItemStack.isSameItemSameComponents(kind, stack));
    }

    /** Loads what of {@code stack} fits on the bed under {@code cap}, shrinking it; how many went on. */
    public int load(ItemStack stack, int cap) {
        if (!bedTakes(stack)) return 0;
        int moved = Math.min(stack.getCount(), Math.max(0, cap - count));
        if (moved <= 0) return 0;
        if (kind.isEmpty()) kind = stack.copyWithCount(1);
        count += moved;
        stack.shrink(moved);
        return moved;
    }

    /** Takes {@code n} off the bed; the bed forgets its kind when empty. */
    public void use(int n) {
        count = Math.max(0, count - n);
        if (count == 0) kind = ItemStack.EMPTY;
    }

    /** The whole bed as stacks; the bed is empty after. */
    public List<ItemStack> clearBed() {
        List<ItemStack> out = new ArrayList<>();
        int left = count;
        while (left > 0 && !kind.isEmpty()) {
            int n = Math.min(left, kind.getMaxStackSize());
            out.add(kind.copyWithCount(n));
            left -= n;
        }
        use(count);
        return out;
    }

    /** Whether the table takes every one of {@code products} in full, all together. */
    public boolean fits(List<ItemStack> products) {
        FormedStock trial = new FormedStock(slots);
        for (ItemStack s : table) trial.table.add(s.copy());
        for (ItemStack p : products) if (!p.isEmpty() && trial.lay(p.copy()) > 0) return false;
        return true;
    }

    /** Lays {@code product} on the table, onto its own kind first; how many didn't fit. */
    public int lay(ItemStack product) {
        int left = product.getCount();
        for (ItemStack s : table) {
            if (left <= 0) break;
            if (!ItemStack.isSameItemSameComponents(s, product)) continue;
            int move = Math.min(left, s.getMaxStackSize() - s.getCount());
            s.grow(move);
            left -= move;
        }
        while (left > 0 && table.size() < slots) {
            int move = Math.min(left, product.getMaxStackSize());
            table.add(product.copyWithCount(move));
            left -= move;
        }
        return left;
    }

    /** Lifts one table stack by index, or all of them ({@code index} negative). */
    public List<ItemStack> lift(int index) {
        if (index < 0) {
            List<ItemStack> all = new ArrayList<>(table);
            table.clear();
            return all;
        }
        return index < table.size() ? List.of(table.remove(index)) : List.of();
    }
}
