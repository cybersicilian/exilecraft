package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A swap lands on a one-ingredient recipe (#1624): stonecutting and smelting hand out a fresh ingredient list on every
 * call, so {@link IngredientSwaps#put} sets their field, and the recipe then asks for the replacement.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IngredientSwapsGameTest {
    private IngredientSwapsGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void aSwapLandsOnOneIngredientRecipes(GameTestHelper helper) {
        swapped(helper, new StonecutterRecipe("", Ingredient.of(Items.STONE), new ItemStack(Items.STONE_SLAB, 2)), "stonecutting");
        swapped(helper, new SmeltingRecipe("", CookingBookCategory.BLOCKS, Ingredient.of(Items.COBBLESTONE),
                new ItemStack(Items.STONE), 0.1F, 200), "smelting");
        helper.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void cauldronConversionTakesTheRecoveredPot(GameTestHelper helper) {
        var id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cauldron_from_vanilla");
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().byKey(id).orElseThrow().value();
        var result = recipe.getResultItem(level.registryAccess());
        var input = recipe.getIngredients().getFirst();
        helper.assertTrue(input.test(new ItemStack(Items.CAULDRON)), "recovered cauldron no longer converts");
        helper.assertTrue(!input.test(result), "cauldron asks for its own result");
        helper.succeed();
    }

    private static void swapped(GameTestHelper helper, Recipe<?> recipe, String kind) {
        Ingredient to = Ingredient.of(Items.DIORITE);
        helper.assertTrue(IngredientSwaps.put(recipe, recipe.getIngredients(), 0, to), "the swap should land on " + kind);
        helper.assertTrue(recipe.getIngredients().get(0) == to, kind + " should now ask for the replacement");
        helper.assertTrue(recipe.getIngredients().get(0).test(new ItemStack(Items.DIORITE)), kind + " should take diorite");
    }
}
