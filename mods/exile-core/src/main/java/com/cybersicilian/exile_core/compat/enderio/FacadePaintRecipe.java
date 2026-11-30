package com.cybersicilian.exile_core.compat.enderio;

import com.enderio.enderio.content.conduits.facades.ConduitFacadeItem;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.init.EIODataComponents;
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

/**
 * A facade takes a block's look at the bench: one facade and one block in the grid give the facade painted as that
 * block, and the block comes back. This replaces Ender IO's Painting Machine (cut), so hiding wires inside walls needs
 * no machine and no power (Act 1).
 */
public final class FacadePaintRecipe extends CustomRecipe {

    public FacadePaintRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** The facade and the block, or null when the grid is not exactly one of each. */
    private static ItemStack[] parts(CraftingInput input) {
        ItemStack facade = ItemStack.EMPTY;
        ItemStack paint = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof ConduitFacadeItem && facade.isEmpty()) {
                facade = s;
            } else if (s.getItem() instanceof BlockItem && !(s.getItem() instanceof ConduitFacadeItem) && paint.isEmpty()) {
                paint = s;
            } else {
                return null;
            }
        }
        return facade.isEmpty() || paint.isEmpty() ? null : new ItemStack[] {facade, paint};
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parts(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack[] p = parts(input);
        if (p == null) return ItemStack.EMPTY;
        Block block = ((BlockItem) p[1].getItem()).getBlock();
        ItemStack out = p[0].copyWithCount(1);
        out.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(block));
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.getItem() instanceof BlockItem && !(s.getItem() instanceof ConduitFacadeItem)) {
                left.set(i, s.copyWithCount(1)); // the block is only a pattern; it comes back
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
        return EnergyWires.PAINT_FACADE.get();
    }
}
