package com.cybersicilian.exile_core.vanity;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;

/** A cloak and shears: the cloak in its next cut ({@link CloakItem.Cut}), the shears given back. */
public class CloakCutRecipe extends CustomRecipe {
    public CloakCutRecipe(CraftingBookCategory category) { super(category); }

    private static boolean shears(ItemStack s) { return s.is(Items.SHEARS) || s.is(Tags.Items.TOOLS_SHEAR); }

    private static ItemStack cloak(CraftingInput input) {
        ItemStack cloak = ItemStack.EMPTY;
        int cutters = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof CloakItem && cloak.isEmpty()) cloak = s;
            else if (shears(s)) cutters++;
            else return ItemStack.EMPTY;
        }
        return cutters == 1 ? cloak : ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return !cloak(input).isEmpty(); }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack cloak = cloak(input);
        if (cloak.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = cloak.copyWithCount(1);
        out.set(CloakItem.CUT.get(), CloakItem.cut(cloak).next());
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> out = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) if (shears(input.getItem(i))) out.set(i, input.getItem(i).copyWithCount(1));
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Vanity.CLOAK_CUT_RECIPE.get(); }
}
