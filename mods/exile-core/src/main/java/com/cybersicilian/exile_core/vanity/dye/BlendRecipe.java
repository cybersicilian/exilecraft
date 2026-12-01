package com.cybersicilian.exile_core.vanity.dye;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Two to four plain dyes and one glass bottle make a blend: a wearable dye whose colours are the dyes' texture colours
 * in grid order (left to right, top to bottom; the first is worn at the feet). Anything else in the grid, a mordant or
 * an effect dye's dyestuff, means it is not a blend, so the generated kind recipes keep their grids.
 */
public class BlendRecipe extends CustomRecipe {
    public BlendRecipe(CraftingBookCategory category) { super(category); }

    /** The blend's colours (0xRRGGBB), or null when the grid is not a blend. */
    @Nullable
    static List<Integer> colours(CraftingInput input) {
        List<Integer> colours = new ArrayList<>();
        int bottles = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(Items.GLASS_BOTTLE)) {
                bottles++;
                continue;
            }
            DyeColor c = Dyes.plainColour(s);
            if (c == null) return null;
            colours.add(c.getTextureDiffuseColor() & 0xFFFFFF);
        }
        return bottles == 1 && colours.size() >= DyeBlend.MIN && colours.size() <= DyeBlend.MAX ? colours : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return colours(input) != null; }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        List<Integer> colours = colours(input);
        return colours == null ? ItemStack.EMPTY : WearableDyeItem.blend(colours);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= DyeBlend.MIN + 1; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Dyes.BLEND_RECIPE.get(); }
}
