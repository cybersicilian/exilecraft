package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * A formed machine's stock of work (#2332), kept in its data under a tag of the behaviour's choosing: an input bed of
 * a counted material and optional reserves, and an output table of up to {@code slots} stacks of anything. The lumber mill's deck
 * and sorting table use it; the stoneworks yard's {@code YardStore} is the same shape and can move onto it.
 */
public final class FormedStock {
    private final int slots;
    private ItemStack kind = ItemStack.EMPTY;
    private int count;
    private boolean mixed;
    private final List<ItemStack> reserves = new ArrayList<>();
    private final List<Integer> amounts = new ArrayList<>();

    /** Only the three recipe-driven processors opt into a mixed bed. All materials share the original cap. */
    public FormedStock mixed(boolean allow) { mixed = allow; return this; }
    public int total() { return count + amounts.stream().mapToInt(Integer::intValue).sum(); }
    public int kinds() { return kind.isEmpty() ? 0 : 1 + reserves.size(); }
    public ItemStack kind(int i) { return i == 0 ? kind : reserves.get(i - 1); }
    public int count(int i) { return i == 0 ? count : amounts.get(i - 1); }

    public int onTable(ItemStack product) {
        return table.stream().filter(s -> ItemStack.isSameItemSameComponents(s, product)).mapToInt(ItemStack::getCount).sum();
    }

    private int index(ItemStack stack) {
        for (int i = 0; i < kinds(); i++) if (ItemStack.isSameItemSameComponents(kind(i), stack)) return i;
        return -1;
    }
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
        if (s.count == 0) s.kind = ItemStack.EMPTY;
        for (Tag e : t.getList("reserves", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) e;
            var material = ItemStack.parseOptional(registries, row.getCompound("kind"));
            int n = row.getInt("count");
            if (material.isEmpty() || n < 1 || s.kinds() >= 8) continue;
            if (s.count == 0) { s.kind = material; s.count = n; }
            else { s.reserves.add(material); s.amounts.add(n); }
        }
        for (Tag e : t.getList("table", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) e);
            if (!stack.isEmpty() && s.table.size() < slots) s.table.add(stack);
        }
        return s;
    }

    /** Called only after the detached mutation succeeds. A simulated transfer never reaches this write. */
    public void write(FormedMachine m, String tag, String inlet, String outlet) {
        var previous = m.data().getCompound(tag);
        write(m.data(), tag, m.level().registryAccess());
        StockMotion.committed(m, previous, m.data().getCompound(tag), table, "table", inlet, outlet);
    }

    public void write(CompoundTag data, String tag, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        if (!kind.isEmpty()) t.put("kind", kind.save(registries));
        t.putInt("count", count);
        if (!reserves.isEmpty()) {
            var extra = new ListTag();
            for (int i = 1; i < kinds(); i++) {
                var row = new CompoundTag();
                row.put("kind", kind(i).save(registries));
                row.putInt("count", count(i));
                extra.add(row);
            }
            t.put("reserves", extra);
        }
        ListTag list = new ListTag();
        for (ItemStack s : table) if (!s.isEmpty()) list.add(s.save(registries));
        t.put("table", list);
        data.put(tag, t);
    }

    public ItemStack kind() { return kind; }

    public int count() { return count; }

    public MachinePanel.Flow withReserves(MachinePanel.Flow flow) {
        if (reserves.isEmpty()) return flow;
        var in = new ArrayList<>(flow.in());
        for (int i = 1; i < kinds(); i++) {
            var sample = kind(i).copyWithCount(Math.min(count(i), kind(i).getMaxStackSize()));
            in.add(new MachinePanel.Buffer(sample, (float) count(i) / total(), in.getFirst().tint(), false,
                    sample.getHoverName(), MachinePanel.Buffer.TAKE, Integer.toString(count(i))));
        }
        return new MachinePanel.Flow(List.copyOf(in), flow.progress(), flow.out());
    }

    public int slots() { return slots; }

    public List<ItemStack> table() { return table; }

    /** Items on the table, all stacks together. */
    public int made() {
        int n = 0;
        for (ItemStack s : table) n += s.getCount();
        return n;
    }

    /** Manual beds admit one material. Queues can address up to eight distinct materials. */
    public boolean bedTakes(ItemStack stack) {
        return !stack.isEmpty() && (kind.isEmpty() || ItemStack.isSameItemSameComponents(kind, stack)
                || mixed && (kinds() < 8 || index(stack) >= 0));
    }

    /** Loads what of {@code stack} fits on the bed under {@code cap}, shrinking it; how many went on. */
    public int load(ItemStack stack, int cap) {
        if (!bedTakes(stack)) return 0;
        int moved = Math.min(stack.getCount(), Math.max(0, cap - total()));
        if (moved <= 0) return 0;
        int i = index(stack);
        if (kind.isEmpty() || i == 0) {
            if (kind.isEmpty()) kind = stack.copyWithCount(1);
            count += moved;
        } else if (i < 0) {
            reserves.add(stack.copyWithCount(1));
            amounts.add(moved);
        } else amounts.set(i - 1, amounts.get(i - 1) + moved);
        stack.shrink(moved);
        return moved;
    }

    /** Takes {@code n} off the bed; the bed forgets its kind when empty. */
    public void use(int n) {
        count = Math.max(0, count - n);
        if (count == 0) {
            kind = reserves.isEmpty() ? ItemStack.EMPTY : reserves.removeFirst();
            if (!amounts.isEmpty()) count = amounts.removeFirst();
        }
    }

    public void use(int i, int n) {
        if (i == 0) { use(n); return; }
        int left = count(i) - n;
        if (left > 0) amounts.set(i - 1, left);
        else { reserves.remove(i - 1); amounts.remove(i - 1); }
    }

    public ItemStack take(int i) {
        if (i < 0 || i >= kinds()) return ItemStack.EMPTY;
        var result = kind(i).copyWithCount(Math.min(count(i), kind(i).getMaxStackSize()));
        use(i, result.getCount());
        return result;
    }

    /** The whole bed as stacks; the bed is empty after. */
    public List<ItemStack> clearBed() {
        List<ItemStack> out = new ArrayList<>();
        while (count > 0 && !kind.isEmpty()) out.add(take(0));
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
