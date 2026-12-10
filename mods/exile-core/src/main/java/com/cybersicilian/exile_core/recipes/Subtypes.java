package com.cybersicilian.exile_core.recipes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Which variants of an item are looked up apart: a ramp of each material, a brew of each effect. An item nobody has named
 * here is one thing whatever components it carries. The viewer's library adds what other mods tell it ({@link #others}).
 */
public final class Subtypes {
    private static final Map<Item, Function<ItemStack, String>> OURS = new ConcurrentHashMap<>();
    private static Function<ItemStack, String> others = s -> "";

    private Subtypes() {}

    /** The variant an item's stack is, as any words that differ when it does. */
    public static void register(Item item, Function<ItemStack, String> variant) { OURS.put(item, variant); }

    /** An item whose components each make another thing. */
    public static void byComponents(Item item) { register(item, s -> s.getComponentsPatch().toString()); }

    /** What other mods say of their items; asked for items not registered here. */
    public static void others(Function<ItemStack, String> variant) { others = variant; }

    public static void each(BiConsumer<Item, Function<ItemStack, String>> to) { OURS.forEach(to); }

    static String of(ItemStack stack) {
        Function<ItemStack, String> ours = OURS.get(stack.getItem());
        return ours != null ? ours.apply(stack) : others.apply(stack);
    }
}
