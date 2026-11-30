package com.cybersicilian.exile_ramps;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The ramp recipe spelled out for recipe viewers, which can't read a custom recipe: one display per stairs item,
 * {@link RampRecipe#STAIRS} of it making one ramp of that material. Viewer-neutral (no EMI types), so the list is
 * testable on a server; {@code compat/emi/RampEmiPlugin} turns it into EMI crafting pages.
 */
public final class RampDisplays {
    private RampDisplays() {}

    /** {@code id} is a synthetic recipe id, {@code exile_ramps:/ramp/<namespace>/<stairs path>}. */
    public record Display(ResourceLocation id, Item stairs, ItemStack ramp) {}

    /** One display per stairs item in the game, in registry order (needs tags bound: a loaded world). */
    public static List<Display> all() {
        List<Display> out = new ArrayList<>();
        for (Item stairs : RampMaterial.allStairs()) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(stairs);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileRamps.MODID, "/ramp/" + key.getNamespace() + "/" + key.getPath());
            out.add(new Display(id, stairs, RampItem.of(((BlockItem) stairs).getBlock())));
        }
        return out;
    }
}
