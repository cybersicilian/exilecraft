package com.cybersicilian.exile_core.crafting;

import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

/**
 * {@code exile_core:shaped_colour} (#2787): a shaped recipe ({@link GridShapedRecipe}'s JSON, up to 6x6) whose result
 * carries the dye of what it is made from: the {@code minecraft:base_color} of the first ingredient in grid order that
 * has one (left to right, top to bottom, as {@code DyeClothesRecipe} reads its dyes). With none dyed, the result is as
 * the recipe writes it. Clothes cut from dyed leather keep the leather's colour this way; any recipe whose result reads
 * {@code base_color} (a garment, a cloak, a banner) can use the type.
 */
public class ColourShapedRecipe extends GridShapedRecipe {
    public ColourShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result,
                              boolean showNotification) {
        super(group, category, pattern, result, showNotification);
    }

    /** The dye of the first dyed stack in {@code input}, in grid order, or null. */
    @Nullable
    public static DyeColor colour(CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            DyeColor c = input.getItem(i).get(DataComponents.BASE_COLOR);
            if (c != null) return c;
        }
        return null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack out = super.assemble(input, registries);
        DyeColor c = colour(input);
        if (c != null && !out.isEmpty()) out.set(DataComponents.BASE_COLOR, c);
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return CraftingRegistry.COLOUR_SHAPED.get(); }
}
