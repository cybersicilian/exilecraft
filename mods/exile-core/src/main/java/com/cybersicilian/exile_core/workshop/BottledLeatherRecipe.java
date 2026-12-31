package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.vanity.Clothes;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * A vat presents its liquid as a dye bottle. Plain leather carries a named cloth colour, unlike
 * armour's blended RGB. Let the vat perform the craft and account for the dye and the bottle.
 */
public final class BottledLeatherRecipe extends CustomRecipe {
    private static final ResourceLocation BOTTLE = ResourceLocation.fromNamespaceAndPath("amendments", "dye_bottle");

    public BottledLeatherRecipe(CraftingBookCategory category) { super(category); }

    private record Dip(ItemStack hide, DyeColor colour, int bottle) {}

    @Nullable
    private static Dip read(CraftingInput input) {
        if (input.ingredientCount() != 2) return null;
        ItemStack hide = ItemStack.EMPTY;
        int bottle = -1;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(Items.LEATHER)) hide = stack;
            else if (BOTTLE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) bottle = i;
        }
        if (hide.isEmpty() || bottle < 0) return null;
        var tint = input.getItem(bottle).get(DataComponents.DYED_COLOR);
        if (tint == null) return null;
        DyeColor colour = TextileDye.nearest(tint.rgb());
        return hide.get(DataComponents.BASE_COLOR) == colour ? null : new Dip(hide, colour, bottle);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return read(input) != null; }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Dip dip = read(input);
        if (dip == null) return ItemStack.EMPTY;
        ItemStack result = dip.hide().copyWithCount(1);
        result.set(DataComponents.BASE_COLOR, dip.colour());
        result.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.dyed_leather",
                Component.translatable("color.minecraft." + dip.colour().getSerializedName())));
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> rest = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        Dip dip = read(input);
        if (dip != null) rest.set(dip.bottle(), new ItemStack(Items.GLASS_BOTTLE));
        return rest;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return Clothes.BOTTLED_LEATHER.get(); }
}
