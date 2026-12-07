package com.cybersicilian.exile_core.storage.pouch;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/**
 * What a parts pouch holds, kept in vanilla's {@link BundleContents} component so the bundle's codec, network sync,
 * tooltip grid and drop-on-destroy all carry over unchanged. Vanilla bundles fill by weight (64 items at most); a
 * pouch fills by count instead: up to {@link #CAPACITY} small items ({@link Pouches#SMALL_ITEMS}) of any mix.
 * One list entry per kind, newest first as in vanilla; an entry never exceeds its item's stack size, so a large count
 * of one kind is several entries. All methods are pure: they return new contents and leave their inputs alone.
 */
public final class PouchContents {
    /** How many small items one pouch holds (Ian, 2026-12-06: "up to 512 small items like screws, gemstones"). */
    public static final int CAPACITY = 512;

    private PouchContents() {}

    public static BundleContents of(ItemStack pouch) {
        return pouch.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
    }

    public static int total(BundleContents c) {
        int n = 0;
        for (ItemStack s : c.items()) n += s.getCount();
        return n;
    }

    public static int room(BundleContents c) {
        return Math.max(0, CAPACITY - total(c));
    }

    /** Whether {@code stack} may go in a pouch at all: a small item, and never another container item. */
    public static boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && stack.is(Pouches.SMALL_ITEMS) && stack.canFitInsideContainerItems()
                && !stack.has(DataComponents.BUNDLE_CONTENTS);
    }

    /** How many of {@code stack} would fit. */
    public static int fits(BundleContents c, ItemStack stack) {
        return accepts(stack) ? Math.min(stack.getCount(), room(c)) : 0;
    }

    /** How many of this exact kind (item and components) the pouch holds. */
    public static int countOf(BundleContents c, ItemStack kind) {
        int n = 0;
        for (ItemStack s : c.items()) if (ItemStack.isSameItemSameComponents(s, kind)) n += s.getCount();
        return n;
    }

    /** The kinds held, one stack each (count 1), in the order the pouch lists them. */
    public static List<ItemStack> kinds(BundleContents c) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : c.items()) {
            if (out.stream().noneMatch(k -> ItemStack.isSameItemSameComponents(k, s))) out.add(s.copyWithCount(1));
        }
        return out;
    }

    /** The contents with {@code n} of {@code kind} added at the front (caller checked {@link #fits}). */
    public static BundleContents add(BundleContents c, ItemStack kind, int n) {
        if (n <= 0) return c;
        return regroup(c, kind, countOf(c, kind) + n);
    }

    /** The contents with up to {@code n} of {@code kind} taken out; {@link #countOf} says how many that was. */
    public static BundleContents remove(BundleContents c, ItemStack kind, int n) {
        if (n <= 0) return c;
        return regroup(c, kind, Math.max(0, countOf(c, kind) - n));
    }

    /** The entry a right-click takes out: the newest, whole, as vanilla's {@code removeOne}; null when empty. */
    @Nullable
    public static ItemStack first(BundleContents c) {
        return c.isEmpty() ? null : c.getItemUnsafe(0).copy();
    }

    /** {@code kind} set to {@code count} (split into stack-sized entries at the front), every other kind as it was. */
    private static BundleContents regroup(BundleContents c, ItemStack kind, int count) {
        List<ItemStack> out = new ArrayList<>();
        int per = Math.max(1, kind.getMaxStackSize());
        for (int left = count; left > 0; left -= per) out.add(kind.copyWithCount(Math.min(per, left)));
        for (ItemStack s : c.items()) if (!ItemStack.isSameItemSameComponents(s, kind)) out.add(s.copy());
        return new BundleContents(out);
    }
}
