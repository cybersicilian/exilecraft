package com.cybersicilian.exile_core.hunt.pelt;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Salting a pelt, shapeless: one unsalted pelt and one salt ({@code #c:dusts/salt}) make the same pelt, salted, ready
 * to hang whole on a drying rack. Two cells, so a crafting stump. The species stays on it.
 */
public final class PeltSaltRecipe extends CustomRecipe {
    public static final TagKey<Item> SALT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/salt"));

    public PeltSaltRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack pelt = ItemStack.EMPTY;
        int salt = 0, filled = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            filled++;
            if (s.is(SALT)) salt++;
            else if (s.is(Pelts.PELT.get()) && !s.has(Pelts.SALTED.get())) pelt = s;
            else return ItemStack.EMPTY;
        }
        if (filled != 2 || salt != 1 || pelt.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = pelt.copyWithCount(1);
        out.set(Pelts.SALTED.get(), Unit.INSTANCE);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Pelts.SALTING.get();
    }
}
