package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.storage.StockpileRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** A banner and one cordage (string, twine, rope fibre) make a cloak with the banner's colour and pattern (design the pattern at the loom first). */
public class CloakRecipe extends CustomRecipe {
    public CloakRecipe(CraftingBookCategory category) { super(category); }

    private static ItemStack banner(CraftingInput input) {
        ItemStack banner = ItemStack.EMPTY;
        int cords = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof BannerItem && banner.isEmpty()) banner = s;
            else if (s.is(StockpileRegistry.CORDAGE)) cords++;
            else return ItemStack.EMPTY;
        }
        return cords == 1 ? banner : ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return !banner(input).isEmpty(); }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack banner = banner(input);
        if (banner.isEmpty()) return ItemStack.EMPTY;
        ItemStack cloak = CloakItem.of(((BannerItem) banner.getItem()).getColor());
        BannerPatternLayers patterns = banner.get(DataComponents.BANNER_PATTERNS);
        if (patterns != null) cloak.set(DataComponents.BANNER_PATTERNS, patterns);
        return cloak;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Vanity.CLOAK_RECIPE.get(); }
}
