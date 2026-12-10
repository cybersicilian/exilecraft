package com.cybersicilian.exile_wilderness.world.atlas;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Copying an atlas (#2974, from #520): an atlas with maps in it and a blank book make a second atlas holding the same
 * maps, and the first stays in the grid, as vanilla copies a written book. The two share map ids, so whichever is
 * carried draws those maps and both see it; a map either one starts later is its own. An empty atlas has nothing to
 * copy (a book and a map make one).
 */
public final class AtlasCopyRecipe extends CustomRecipe {
    public AtlasCopyRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !source(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack atlas = source(input);
        return atlas.isEmpty() ? ItemStack.EMPTY : atlas.copyWithCount(1);
    }

    /** The atlas being copied: exactly one atlas with maps and one book in the grid, else empty. */
    private static ItemStack source(CraftingInput input) {
        ItemStack atlas = ItemStack.EMPTY;
        int books = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (s.is(Items.BOOK)) {
                books++;
            } else if (s.getItem() instanceof AtlasItem && atlas.isEmpty()) {
                atlas = s;
            } else {
                return ItemStack.EMPTY;
            }
        }
        return books == 1 && !atlas.isEmpty() && !AtlasItem.contents(atlas).maps().isEmpty() ? atlas : ItemStack.EMPTY;
    }

    /** The original atlas goes back into its cell; only the book is used up. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.getItem() instanceof AtlasItem) {
                left.set(i, s.copyWithCount(1));
            }
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Atlases.COPY.get();
    }
}
