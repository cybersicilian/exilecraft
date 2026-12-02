package com.cybersicilian.exile_core.gear;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A new stack of an item as its maker hands it over: for most items just the item, but some are nothing without
 * their parts (a Tinkers tool needs real materials, or it is a broken shell). Anything that hands out made goods (a
 * shopkeeper's offer, a relic forged on a tool, loot written in code) asks here instead of {@code new ItemStack}.
 * Compat registers a {@link Maker} for the items it knows how to finish; Exile Tinkers does for Tinkers tools.
 */
public final class Wares {
    /** Finishes {@code item} as a new stack of {@code count}, or empty when it is not this maker's kind of item. */
    @FunctionalInterface
    public interface Maker {
        Optional<ItemStack> make(Item item, int count);

        /** As {@link #make(Item, int)}, of {@code prefer} materials (ids, first choice first) where they fit. */
        default Optional<ItemStack> make(Item item, int count, List<String> prefer) { return make(item, count); }
    }

    private static final List<Maker> MAKERS = new CopyOnWriteArrayList<>();

    private Wares() {}

    public static void register(Maker maker) {
        MAKERS.add(maker);
    }

    /** The item as made: the first maker that knows it, else a plain stack. */
    public static ItemStack make(Item item, int count) { return make(item, count, List.of()); }

    /** The item as made, of {@code prefer} materials where its maker can use them. */
    public static ItemStack make(Item item, int count, List<String> prefer) {
        for (Maker m : MAKERS) {
            Optional<ItemStack> made = m.make(item, count, prefer);
            if (made.isPresent()) return made.get();
        }
        return new ItemStack(item, count);
    }
}
