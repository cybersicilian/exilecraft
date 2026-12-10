package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a grain silo holds (#2355): one kind of grain, in bulk, as a count. Kept in the formed machine's data under
 * {@value #TAG}. The grain is sealed while it is in: a stamped stack's batch day is moved on by
 * {@link Spoilage#leaveStorage(long, long, Spoilage.Storage)} at {@link Spoilage.Storage#SEALED} when it comes out, so
 * it leaves exactly as old as it went in (the crock's rule, {@code pottery/PotteryStorageBlockEntity}, at the silo's
 * own factor). Two batches poured together keep the older day ({@link Spoilage#merge}), as stacks do. Only
 * {@link #GRAINS} go in; the rest of the larder keeps by its own rules.
 *
 * <p>{@link #locked} keeps the kind when the silo runs empty, so it never takes another grain (the panel's lock).
 */
final class SiloStore {
    static final String TAG = "silo";
    /** The grains a silo takes: {@code data/exile_core/tags/item/silo_grains.json}. */
    static final TagKey<Item> GRAINS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "silo_grains"));
    /** Items each interior cell holds before upgrades: eight stacks of grain a block of space. */
    static final int PER_CELL = 512;
    private static final long NONE = Long.MIN_VALUE;

    /** The kind, one of it, as first poured (its stamp's day is overridden by {@link #batch}); empty when the silo has held nothing (or was emptied unlocked). */
    private ItemStack kind = ItemStack.EMPTY;
    private int count;
    /** The batch day as it stood on {@link #stored}; {@link #NONE} when the grain carries no stamp. */
    private long batch = NONE;
    private long stored;
    private boolean locked;

    static SiloStore read(CompoundTag data, HolderLookup.Provider registries) {
        SiloStore s = new SiloStore();
        CompoundTag t = data.getCompound(TAG);
        if (t.isEmpty()) return s;
        s.kind = ItemStack.parseOptional(registries, t.getCompound("kind"));
        s.count = Math.max(0, t.getInt("count"));
        s.batch = t.contains("batch") ? t.getLong("batch") : NONE;
        s.stored = t.getLong("stored");
        s.locked = t.getBoolean("locked");
        return s;
    }

    void write(CompoundTag data, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        if (!kind.isEmpty()) t.put("kind", kind.save(registries));
        t.putInt("count", count);
        if (batch != NONE) t.putLong("batch", batch);
        t.putLong("stored", stored);
        t.putBoolean("locked", locked);
        data.put(TAG, t);
    }

    ItemStack kind() { return kind; }

    int count() { return count; }

    boolean locked() { return locked; }

    /** Locks the kind (only with a kind to lock), or frees it; an empty unlocked silo forgets its kind. */
    boolean toggleLock() {
        if (!locked && kind.isEmpty()) return false;
        locked = !locked;
        if (!locked && count == 0) kind = ItemStack.EMPTY;
        return true;
    }

    /** Whether {@code stack} is a grain this silo takes now: any grain when it holds no kind, else only its kind. */
    boolean takes(ItemStack stack) {
        return !stack.isEmpty() && stack.is(GRAINS) && (kind.isEmpty() || same(kind, stack));
    }

    /** Whether the stack is a grain of another kind than the one held (the hatch refuses it with the kind shown). */
    boolean otherKind(ItemStack stack) {
        return !stack.isEmpty() && stack.is(GRAINS) && !kind.isEmpty() && !same(kind, stack);
    }

    /** Pours as much of {@code stack} as fits under {@code capacity}, shrinking it; returns how many went in. */
    int pour(ItemStack stack, int capacity, long today) {
        if (!takes(stack)) return 0;
        int moved = Math.min(stack.getCount(), Math.max(0, capacity - count));
        if (moved <= 0) return 0;
        FoodStamp s = stack.get(ExileFood.STAMP.get());
        if (s != null) {
            long now = settled(today);
            batch = now == NONE || count == 0 ? s.batchDay() : Spoilage.merge(now, s.batchDay());
        } else if (count == 0) {
            batch = NONE;
        } else {
            batch = settled(today);
        }
        stored = today;
        if (kind.isEmpty() || count == 0) kind = stack.copyWithCount(1);   // a stamp's grade and shelf ride on the kind; the day is ours
        count += moved;
        stack.shrink(moved);
        return moved;
    }

    /** Takes up to {@code n} (one stack at most), stamped with the batch day it leaves with. */
    ItemStack take(int n, long today) {
        int out = Math.min(Math.min(n, count), kind.isEmpty() ? 0 : kind.getMaxStackSize());
        if (out <= 0) return ItemStack.EMPTY;
        ItemStack stack = stamped(out, today);
        count -= out;
        if (count == 0 && !locked) {
            kind = ItemStack.EMPTY;
            batch = NONE;
        }
        return stack;
    }

    /** Everything held, as stacks (unforming); the store is empty after. */
    List<ItemStack> drain(long today) {
        List<ItemStack> out = new ArrayList<>();
        while (count > 0) {
            ItemStack s = take(count, today);
            if (s.isEmpty()) break;
            out.add(s);
        }
        count = 0;
        return out;
    }

    /** The batch day the grain would leave with today: what went in, aged not a day while sealed. */
    long settled(long today) {
        if (batch == NONE) return NONE;
        return Spoilage.leaveStorage(batch, Math.max(0, today - stored), Spoilage.Storage.SEALED);
    }

    /** Days the held grain had aged before it went in (0 for unstamped grain). */
    long ageDays(long today) {
        long day = settled(today);
        return day == NONE ? 0 : Math.max(0, today - day);
    }

    private ItemStack stamped(int n, long today) {
        ItemStack out = kind.copyWithCount(n);
        FoodStamp s = out.get(ExileFood.STAMP.get());
        long day = settled(today);
        if (s != null && day != NONE)
            out.set(ExileFood.STAMP.get(), new FoodStamp(day, s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        return out;
    }

    /** One kind: the same item and components, the stamp aside. */
    static boolean same(ItemStack a, ItemStack b) {
        if (!ItemStack.isSameItem(a, b)) return false;
        ItemStack ca = a.copyWithCount(1), cb = b.copyWithCount(1);
        ca.remove(ExileFood.STAMP.get());
        cb.remove(ExileFood.STAMP.get());
        return ItemStack.isSameItemSameComponents(ca, cb);
    }
}
