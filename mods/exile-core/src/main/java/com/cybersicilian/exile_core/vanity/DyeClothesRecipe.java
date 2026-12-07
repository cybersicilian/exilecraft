package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.vanity.dye.Dyes;
import java.util.ArrayList;
import java.util.List;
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

/**
 * A garment and plain dyes: the garment in their colours. The first dye, in grid order, colours its cloth; a second, for a
 * piece with a second cloth (a pointed hat's stars), colours that.
 */
public class DyeClothesRecipe extends CustomRecipe {
    public DyeClothesRecipe(CraftingBookCategory category) { super(category); }

    private record Dyeing(ItemStack garment, @Nullable DyeColor colour, @Nullable DyeColor second) {}

    @Nullable
    private static Dyeing read(CraftingInput input) {
        ItemStack garment = ItemStack.EMPTY;
        List<DyeColor> dyes = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            DyeColor dye = Dyes.plainColour(s);
            if (dye != null) dyes.add(dye);
            else if (s.getItem() instanceof ClothesItem && garment.isEmpty()) garment = s;
            else return null;
        }
        if (garment.isEmpty() || dyes.isEmpty()) return null;
        Clothes.Piece p = ((ClothesItem) garment.getItem()).piece();
        int takes = (p.cloth() ? 1 : 0) + (p.second() ? 1 : 0);
        if (dyes.size() > takes) return null;
        return p.cloth() ? new Dyeing(garment, dyes.get(0), dyes.size() > 1 ? dyes.get(1) : null) : new Dyeing(garment, null, dyes.get(0));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return read(input) != null; }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Dyeing d = read(input);
        if (d == null) return ItemStack.EMPTY;
        ItemStack out = d.garment.copyWithCount(1);
        if (d.colour != null) out.set(DataComponents.BASE_COLOR, d.colour);
        if (d.second != null) out.set(Clothes.SECOND_COLOUR.get(), d.second);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Clothes.DYE_RECIPE.get(); }
}
