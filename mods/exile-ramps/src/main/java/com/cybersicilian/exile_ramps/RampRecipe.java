package com.cybersicilian.exile_ramps;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Two matching stairs, anywhere in the grid, make one ramp of their material. One recipe covers every stairs block in
 * the game (Ian: ramps "consistently available like stairs"), so a mod that adds stairs adds ramps with no data.
 */
public class RampRecipe extends CustomRecipe {
    /** Stairs per ramp: two stairs are a block and a half, near the two blocks' worth a ramp holds. */
    public static final int STAIRS = 2;

    public RampRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return stairsIn(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack stairs = stairsIn(input);
        return stairs == null ? ItemStack.EMPTY : RampItem.of(RampMaterial.stairsOf(stairs));
    }

    /** The stairs if the grid holds exactly {@link #STAIRS} of one stairs item and nothing else. */
    private static ItemStack stairsIn(CraftingInput input) {
        ItemStack first = null;
        int count = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (!RampMaterial.isStairs(stack) || (first != null && !stack.is(first.getItem()))) return null;
            if (first == null) first = stack;
            count++;
        }
        return count == STAIRS ? first : null;
    }

    /**
     * Two of any stairs, for whatever gathers ingredients for a recipe it can't read (a craft-from-nearby rack): the
     * "of one kind" rule stays {@link #matches}'s, so such a gatherer checks its pick against it.
     */
    @Override
    public NonNullList<Ingredient> getIngredients() {
        Ingredient stairs = Ingredient.of(ItemTags.STAIRS);
        return NonNullList.of(Ingredient.EMPTY, stairs, stairs);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= STAIRS;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RampRegistry.RECIPE.get();
    }
}
