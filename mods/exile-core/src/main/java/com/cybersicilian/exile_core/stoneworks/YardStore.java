package com.cybersicilian.exile_core.stoneworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * What a stoneworks yard holds (#2358), in the formed machine's data under {@value #TAG}: the rubble on the crusher bed
 * (one kind, as a count) and the dressed stone on the tables (up to {@link #TABLE_SLOTS} stacks).
 */
final class YardStore {
    static final String TAG = "yard";
    /** Blocks the bed holds before upgrades. */
    static final int BED = 256;
    /** Stacks of dressed stone the tables hold before the saw stops. */
    static final int TABLE_SLOTS = 9;

    private ItemStack kind = ItemStack.EMPTY;
    private int count;
    private final List<ItemStack> tables = new ArrayList<>();

    static YardStore read(CompoundTag data, HolderLookup.Provider registries) {
        YardStore y = new YardStore();
        CompoundTag t = data.getCompound(TAG);
        y.kind = ItemStack.parseOptional(registries, t.getCompound("kind"));
        y.count = y.kind.isEmpty() ? 0 : Math.max(0, t.getInt("count"));
        for (Tag e : t.getList("tables", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(registries, (CompoundTag) e);
            if (!s.isEmpty()) y.tables.add(s);
        }
        return y;
    }

    void write(CompoundTag data, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        if (!kind.isEmpty()) t.put("kind", kind.save(registries));
        t.putInt("count", count);
        ListTag list = new ListTag();
        for (ItemStack s : tables) if (!s.isEmpty()) list.add(s.save(registries));
        t.put("tables", list);
        data.put(TAG, t);
    }

    ItemStack kind() { return kind; }

    int count() { return count; }

    List<ItemStack> tables() { return tables; }

    int dressed() {
        int n = 0;
        for (ItemStack s : tables) n += s.getCount();
        return n;
    }

    /** Whether the bed takes {@code stack} now: anything when empty, else only its kind. */
    boolean bedTakes(ItemStack stack) {
        return !stack.isEmpty() && (kind.isEmpty() || ItemStack.isSameItemSameComponents(kind, stack));
    }

    /** Loads what of {@code stack} fits on the bed under {@code cap}, shrinking it; how many went on. */
    int load(ItemStack stack, int cap) {
        if (!bedTakes(stack)) return 0;
        int moved = Math.min(stack.getCount(), Math.max(0, cap - count));
        if (moved <= 0) return 0;
        if (kind.isEmpty()) kind = stack.copyWithCount(1);
        count += moved;
        stack.shrink(moved);
        return moved;
    }

    /** Takes {@code n} off the bed (as cut); the bed forgets its kind when empty. */
    void use(int n) {
        count = Math.max(0, count - n);
        if (count == 0) kind = ItemStack.EMPTY;
    }

    /** The whole bed as stacks (unforming); the bed is empty after. */
    List<ItemStack> clearBed() {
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

    /** How many of {@code product} the tables still have room for. */
    int room(ItemStack product) {
        int room = 0;
        for (ItemStack s : tables) if (ItemStack.isSameItemSameComponents(s, product)) room += s.getMaxStackSize() - s.getCount();
        return room + (TABLE_SLOTS - tables.size()) * product.getMaxStackSize();
    }

    /** Lays {@code n} of {@code product} on the tables (call {@link #room} first). */
    void lay(ItemStack product, int n) {
        int left = n;
        for (ItemStack s : tables) {
            if (left <= 0) break;
            if (!ItemStack.isSameItemSameComponents(s, product)) continue;
            int move = Math.min(left, s.getMaxStackSize() - s.getCount());
            s.grow(move);
            left -= move;
        }
        while (left > 0 && tables.size() < TABLE_SLOTS) {
            int move = Math.min(left, product.getMaxStackSize());
            tables.add(product.copyWithCount(move));
            left -= move;
        }
    }

    /** Lifts one table stack by index, or all of them ({@code index} negative). */
    List<ItemStack> lift(int index) {
        if (index < 0) {
            List<ItemStack> all = new ArrayList<>(tables);
            tables.clear();
            return all;
        }
        return index < tables.size() ? List.of(tables.remove(index)) : List.of();
    }
}
