package com.cybersicilian.exile_core.progress;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Items the progression takes out of the pack: every cut, hide and merge row of docs/progression/ledger, which
 * tools/progression/build.py writes into {@code #c:hidden_from_recipe_viewers}. A mob may still hold one (a skeleton's
 * vanilla bow, which its AI needs), but no system hands one to a player: no trade, no lifted pocket.
 */
public final class CutItems {
    public static final TagKey<Item> TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));

    private CutItems() {}

    public static boolean cut(ItemStack stack) {
        return !stack.isEmpty() && stack.is(TAG);
    }
}
