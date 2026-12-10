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
 * The pink cure (#2455, design-calls-food.md call 22), shapeless, a sibling of {@link SaltRecipe}: a salted raw cut of
 * meat ({@code #c:foods/raw_meat}, not fish, not yet cured) and one saltpeter ({@code #c:dusts/saltpeter}) make the same
 * cut marked {@link Pelts#NITRE}. Hung in a larder or curing chamber it cures as any salted cut, and once cured keeps
 * {@link com.cybersicilian.exile.rules.Curing#NITRE_KEEPS} times as long instead of
 * {@link com.cybersicilian.exile.rules.Curing#KEEPS}. Saltpeter's one food job. Two cells, so a crafting stump.
 */
public final class NitreRecipe extends CustomRecipe {
    public static final TagKey<Item> SALTPETER = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/saltpeter"));

    public NitreRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack cut = ItemStack.EMPTY;
        int nitre = 0, filled = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            filled++;
            if (s.is(SALTPETER)) nitre++;
            else if (takes(s)) cut = s;
            else return ItemStack.EMPTY;
        }
        if (filled != 2 || nitre != 1 || cut.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = cut.copyWithCount(1);
        out.set(Pelts.NITRE.get(), Unit.INSTANCE);
        return out;
    }

    /** What the pink cure takes: a salted raw meat cut, not yet cured nor already nitred. */
    public static boolean takes(ItemStack s) {
        return s.is(SaltRecipe.RAW_MEAT) && s.has(Pelts.SALTED.get()) && !s.has(Pelts.NITRE.get())
                && !s.has(com.cybersicilian.exile_core.food.ExileFood.CURED.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Pelts.NITRING.get();
    }
}
