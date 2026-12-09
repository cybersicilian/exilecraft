package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Craft tools in a grid (#2334): a {@code exile_core:tool_shapeless} recipe hands its tool back worn by one, a tool on
 * its last use is worn through, and the pack's sample recipe loads as that type. Shears stand in for a craft tool
 * (they are in {@code #exile_core:tools}), so the test needs no Tinkers tool built.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ToolShapelessGameTest {
    private ToolShapelessGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void aCraftToolComesBackWornByOne(GameTestHelper helper) {
        ToolShapelessRecipe recipe = new ToolShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.STICK, 4),
                NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.SHEARS)));
        ItemStack shears = new ItemStack(Items.SHEARS);
        CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.OAK_PLANKS), shears));
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "a plank and shears should match");
        List<ItemStack> left = recipe.getRemainingItems(input);
        helper.assertTrue(left.get(0).isEmpty(), "the plank is used up");
        helper.assertTrue(left.get(1).is(Items.SHEARS) && left.get(1).getDamageValue() == 1,
                "the shears should come back worn by one, got " + left.get(1) + " at " + left.get(1).getDamageValue());
        helper.assertTrue(shears.getDamageValue() == 0, "the stack in the grid itself is left for the menu to take");

        ItemStack last = new ItemStack(Items.SHEARS);
        last.setDamageValue(last.getMaxDamage() - 1);
        List<ItemStack> spent = recipe.getRemainingItems(CraftingInput.of(2, 1, List.of(new ItemStack(Items.OAK_PLANKS), last)));
        helper.assertTrue(spent.get(1).isEmpty(), "shears on their last use should wear through");

        var loaded = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sawn_sticks"));
        helper.assertTrue(loaded.isPresent() && loaded.get().value() instanceof ToolShapelessRecipe,
                "exile_core:sawn_sticks should load as a tool_shapeless recipe");
        helper.succeed();
    }
}
