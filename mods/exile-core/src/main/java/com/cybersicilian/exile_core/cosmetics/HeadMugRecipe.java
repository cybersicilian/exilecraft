package com.cybersicilian.exile_core.cosmetics;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Both directions of the head mug, shapeless: one head and one clay ball make a mug of that head (two cells, so a
 * crafting stump); one mug alone gives its head back (one cell, so your own grid does it too).
 */
public final class HeadMugRecipe extends CustomRecipe {
    public HeadMugRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack head = ItemStack.EMPTY, mug = ItemStack.EMPTY;
        int clay = 0, filled = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            filled++;
            if (s.is(Items.CLAY_BALL)) clay++;
            else if (s.is(HeadMugs.ITEM.get())) mug = s;
            else if (HeadMugs.skullOf(s.getItem()) != null
                    && s.getComponentsPatch().entrySet().stream().allMatch(e -> e.getKey() == net.minecraft.core.component.DataComponents.PROFILE)) head = s;
            else return ItemStack.EMPTY;
        }
        if (filled == 2 && clay == 1 && !head.isEmpty()) return HeadMugs.mugOf(head);
        if (filled == 1 && !mug.isEmpty()) return HeadMugs.headOf(mug);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HeadMugs.RECIPE.get();
    }
}
