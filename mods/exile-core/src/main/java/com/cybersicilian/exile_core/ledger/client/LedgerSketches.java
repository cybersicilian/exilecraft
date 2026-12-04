package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Sketches for the Leads page: the items a step's pattern names (an id, a glob, a {@code #tag}), drawn one after
 * another, a second each, so "any log" shows oak, then birch, then spruce.
 */
final class LedgerSketches {
    private static final Map<String, List<Item>> CACHE = new HashMap<>();

    private LedgerSketches() {}

    static ItemStack of(String pattern) {
        List<Item> items = CACHE.computeIfAbsent(pattern, LedgerSketches::resolve);
        if (items.isEmpty()) return ItemStack.EMPTY;
        int i = (int) ((System.currentTimeMillis() / 1000) % items.size());
        return new ItemStack(items.get(i));
    }

    private static List<Item> resolve(String pattern) {
        List<Item> out = new ArrayList<>();
        if (pattern.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(pattern.substring(1));
            if (rl == null) return out;
            BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, rl))
                    .ifPresent(set -> { for (Holder<Item> h : set) if (out.size() < 8) out.add(h.value()); });
            return out;
        }
        for (Map.Entry<net.minecraft.resources.ResourceKey<Item>, Item> e : BuiltInRegistries.ITEM.entrySet()) {
            if (HintBook.glob(pattern, e.getKey().location().toString())) {
                out.add(e.getValue());
                if (out.size() >= 8) break;
            }
        }
        return out;
    }

    /** Tags change on reload; forget what was resolved. */
    static void clear() { CACHE.clear(); }
}
