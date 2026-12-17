package com.cybersicilian.exile_tinkers.lapidary;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Gems ground at the millstone, one powder per dye colour (Ian, 2026-12-17). A powder has one use: in the heated melt
 * it stains eight glass, where a dye, most of which burns off, stains two. Which gem grinds to which colour is data,
 * written by {@code tools/progression/generators/nature/gem_powder_gen.py}.
 */
public final class GemPowder {
    public static final Map<DyeColor, DeferredItem<Item>> ITEMS = new EnumMap<>(DyeColor.class);

    private GemPowder() {
    }

    static void register(DeferredRegister.Items items) {
        for (DyeColor dye : DyeColor.values()) ITEMS.put(dye, items.registerSimpleItem(dye.getName() + "_gem_powder"));
    }
}
