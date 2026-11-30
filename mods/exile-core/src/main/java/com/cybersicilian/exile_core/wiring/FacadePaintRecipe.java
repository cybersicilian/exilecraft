package com.cybersicilian.exile_core.wiring;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * A facade takes a block's look at the bench: one facade and one block in the grid give the facade painted as that
 * block, and the block comes back. It stands in for Ender IO's Painting Machine, so hiding wires inside walls needs
 * no machine and no power.
 */
public final class FacadePaintRecipe extends CustomRecipe {

    public FacadePaintRecipe(CraftingBookCategory category) {
        super(category);
    }

    private record Parts(ItemStack facade, Block paint) {}

    private static boolean isPaint(ItemStack s) {
        return s.getItem() instanceof BlockItem bi && !(bi.getBlock() instanceof WireBundleBlock);
    }

    /** The facade and the block, or null when the grid is not exactly one of each. */
    private static @Nullable Parts parts(CraftingInput input) {
        ItemStack facade = ItemStack.EMPTY;
        Block paint = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof FacadeItem && facade.isEmpty()) {
                facade = s;
            } else if (isPaint(s) && paint == null) {
                paint = ((BlockItem) s.getItem()).getBlock();
            } else {
                return null;
            }
        }
        return facade.isEmpty() || paint == null ? null : new Parts(facade, paint);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parts(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Parts p = parts(input);
        if (p == null) return ItemStack.EMPTY;
        ItemStack out = p.facade().copyWithCount(1);
        out.set(Wiring.FACADE_PAINT.get(), p.paint());
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (isPaint(s)) left.set(i, s.copyWithCount(1)); // the block is only a pattern; it comes back
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Wiring.PAINT_FACADE.get();
    }
}
