package com.cybersicilian.exile_core.hunt.pelt;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Salting, shapeless: one unsalted thing and one salt ({@code #c:dusts/salt}, or Core's rock salt) make the same
 * thing, salted ({@link Pelts#SALTED}). Two cells, so a crafting stump.
 * <ul>
 *   <li>Rotten flesh for curing to leather instead of jerky.</li>
 *   <li>A pelt, ready to hang whole on a drying rack; the species stays on it.</li>
 *   <li>A raw cut of meat or fish ({@code #c:foods/raw_meat}, {@code #c:foods/raw_fish}): it keeps
 *       {@link com.cybersicilian.exile_core.food.FoodStacks#SALT_KEEPS} times as long (the food's shelf, its batch
 *       day unchanged).</li>
 * </ul>
 */
public final class SaltRecipe extends CustomRecipe {
    public static final TagKey<Item> SALT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/salt"));
    public static final TagKey<Item> RAW_MEAT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/raw_meat"));
    public static final TagKey<Item> RAW_FISH = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/raw_fish"));

    public SaltRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack salted = ItemStack.EMPTY;
        int salt = 0, filled = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            filled++;
            if (isSalt(s)) salt++;
            else if (saltable(s)) salted = s;
            else return ItemStack.EMPTY;
        }
        if (filled != 2 || salt != 1 || salted.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = salted.copyWithCount(1);
        out.set(Pelts.SALTED.get(), Unit.INSTANCE);
        return out;
    }

    public static boolean isSalt(ItemStack s) {
        return s.is(SALT) || s.is(com.cybersicilian.exile_core.food.campfire.SaltPanBlock.saltItem())
                || s.is(com.cybersicilian.exile_core.alchemy.AlchemyRegistry.ROCK_SALT.get());
    }

    /** What salt takes: a pelt, rotten flesh or a raw cut, not yet salted. */
    public static boolean saltable(ItemStack s) {
        return !s.has(Pelts.SALTED.get()) && (s.is(Pelts.PELT.get()) || s.is(Items.ROTTEN_FLESH)
                || s.is(RAW_MEAT) || s.is(RAW_FISH));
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
