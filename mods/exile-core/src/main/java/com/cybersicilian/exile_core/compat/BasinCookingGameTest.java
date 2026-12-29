package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Create's mixer cooks (#2924): a mixing recipe that makes food, run in a basin a player at hand loaded, puts the food into the
 * output stamped with today's batch day ({@link BasinCooking}), and a dish trains that player's Cooking. The recipe is
 * the first (by id) with item ingredients only, no heat and a food result, a dish if there is one; the test passes
 * (skips) when the pack has none. Registered by {@link CreateCompat} only when Create is loaded.
 */
@PrefixGameTestTemplate(false)
public final class BasinCookingGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private BasinCookingGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void manyullynNeedsTheCrucibleUntilTheMixFinishes(GameTestHelper h) {
        var found = h.getLevel().getRecipeManager()
                .getAllRecipesFor(AllRecipeTypes.MIXING.<net.minecraft.world.item.crafting.RecipeInput, BasinRecipe>getType())
                .stream().filter(r -> r.id().toString().equals("molten_metals:alloying/manyullyn")).findFirst();
        if (found.isEmpty()) {
            h.succeed(); // Core can run without the metal pack. Its recipe presence is checked in the pack test.
            return;
        }
        var recipe = found.get().value();
        var crucible = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_frontier:keepers_crucible"));
        var burner = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:blaze_burner"));
        h.setBlock(AT.below(), burner.defaultBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SEETHING));
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:basin")));
        if (!(h.getBlockEntity(AT) instanceof BasinBlockEntity basin)) {
            h.fail("no basin");
            return;
        }
        var tank = basin.inputTank.getCapability();
        var cobalt = BuiltInRegistries.FLUID.get(ResourceLocation.parse("tconstruct:molten_cobalt"));
        var debris = BuiltInRegistries.FLUID.get(ResourceLocation.parse("tconstruct:molten_debris"));
        h.assertTrue(tank.fill(new FluidStack(cobalt, 270), IFluidHandler.FluidAction.EXECUTE) == 270, "cobalt");
        h.assertTrue(tank.fill(new FluidStack(debris, 90), IFluidHandler.FluidAction.EXECUTE) == 90, "debris");
        h.assertFalse(BasinRecipe.match(basin, recipe), "heat alone allowed Manyullyn");
        h.setBlock(AT.east().south(), crucible);
        h.assertFalse(BasinRecipe.match(basin, recipe), "diagonal crucible counted");
        h.setBlock(AT.east(), crucible);
        h.assertTrue(BasinRecipe.match(basin, recipe), "adjacent crucible missed");
        h.setBlock(AT.east(), Blocks.AIR);
        h.assertFalse(BasinRecipe.apply(basin, recipe), "moved crucible still worked");
        h.setBlock(AT.east(), crucible);
        h.assertTrue(BasinRecipe.apply(basin, recipe), "failed mix consumed inputs or blocked retry");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void aMixedDishIsStampedAndTrainsItsLoader(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<RecipeHolder<BasinRecipe>> found = foodRecipe(level);
        if (found.isEmpty()) {
            ExileCore.LOGGER.info("BasinCookingGameTest: no item-only, unheated mixing recipe makes food; skipped");
            h.succeed();
            return;
        }
        BasinRecipe recipe = found.get().value();
        Food food = FoodStacks.food(recipe.getResultItem(level.registryAccess()));
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "basin")));
        if (!(h.getBlockEntity(AT) instanceof BasinBlockEntity basin)) {
            h.fail("no basin block entity");
            return;
        }
        ServerPlayer cook = MockPlayers.join(h, "exile_basin_cook");
        try {
            BlockPos at = h.absolutePos(AT);
            cook.teleportTo(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5, 0, 0);   // a cook at hand (BasinCooking.NEAR)
            BasinCooking.loaded(basin, cook);
            for (Ingredient in : recipe.getIngredients()) {
                if (in.isEmpty() || in.getItems().length == 0) continue;
                ItemHandlerHelper.insertItemStacked(basin.getInputInventory(), in.getItems()[0].copyWithCount(1), false);
            }
            long before = ExileXp.of(cook).xp(Skill.COOKING);
            h.assertTrue(BasinRecipe.apply(basin, recipe), "the basin did not run " + found.get().id());
            ItemStack made = ItemStack.EMPTY;
            for (int i = 0; i < basin.getOutputInventory().getSlots() && made.isEmpty(); i++) {
                ItemStack s = basin.getOutputInventory().getStackInSlot(i);
                if (FoodStacks.food(s) != null) made = s;
            }
            h.assertFalse(made.isEmpty(), "the basin made no food from " + found.get().id());
            h.assertTrue(made.has(ExileFood.STAMP.get()), "the basin's food was not stamped: " + made);
            if (food != null && food.tier().isDish()) {
                h.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) > before, "the dish did not train its loader's Cooking");
            }
            h.succeed();
        } finally {
            MockPlayers.leave(cook);
        }
    }

    private static Optional<RecipeHolder<BasinRecipe>> foodRecipe(ServerLevel level) {
        return level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.MIXING.<net.minecraft.world.item.crafting.RecipeInput, BasinRecipe>getType())
                .stream()
                .filter(r -> r.value().getFluidIngredients().isEmpty() && r.value().getRequiredHeat() == HeatCondition.NONE)
                .filter(r -> !r.value().getIngredients().isEmpty())
                .filter(r -> FoodStacks.food(r.value().getResultItem(level.registryAccess())) != null)
                .min(Comparator.<RecipeHolder<BasinRecipe>, Integer>comparing(r -> dish(level, r) ? 0 : 1)
                        .thenComparing(r -> r.id().toString()));
    }

    private static boolean dish(ServerLevel level, RecipeHolder<BasinRecipe> r) {
        Food f = FoodStacks.food(r.value().getResultItem(level.registryAccess()));
        return f != null && f.tier().isDish();
    }
}
