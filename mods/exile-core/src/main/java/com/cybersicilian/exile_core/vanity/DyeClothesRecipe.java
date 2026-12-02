package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.vanity.dye.Dyes;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A garment with cloth in it and one plain dye: the garment in that colour. */
public class DyeClothesRecipe extends CustomRecipe {
    public DyeClothesRecipe(CraftingBookCategory category) { super(category); }

    private record Dyeing(ItemStack garment, DyeColor colour) {}

    @Nullable
    private static Dyeing read(CraftingInput input) {
        ItemStack garment = ItemStack.EMPTY;
        DyeColor colour = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            DyeColor dye = Dyes.plainColour(s);
            if (dye != null && colour == null) colour = dye;
            else if (s.getItem() instanceof ClothesItem c && c.piece().cloth() && garment.isEmpty()) garment = s;
            else return null;
        }
        return garment.isEmpty() || colour == null ? null : new Dyeing(garment, colour);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return read(input) != null; }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Dyeing d = read(input);
        if (d == null) return ItemStack.EMPTY;
        ItemStack out = d.garment.copyWithCount(1);
        out.set(DataComponents.BASE_COLOR, d.colour);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Clothes.DYE_RECIPE.get(); }
}
