package com.cybersicilian.exile_core.compat.botania;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import vazkii.botania.api.block.PetalApothecary;
import vazkii.botania.api.recipe.PetalApothecaryRecipe;
import vazkii.botania.common.block.block_entity.PetalApothecaryBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity;

/** Botania bodies of {@code StationXpGameTest} (#1030); only loaded when Botania is. Items go in as a player throws them. */
public final class BotaniaStationChecks {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private BotaniaStationChecks() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("botania", path); }

    public static void placePool(GameTestHelper helper) { helper.setBlock(AT, BuiltInRegistries.BLOCK.get(id("mana_pool"))); }

    public static void placeApothecary(GameTestHelper helper) {
        helper.setBlock(AT, BuiltInRegistries.BLOCK.get(id("petal_apothecary")));
    }

    private static ItemEntity thrown(GameTestHelper helper, ServerPlayer by, ItemStack stack) {
        BlockPos abs = helper.absolutePos(AT);
        ItemEntity item = new ItemEntity(helper.getLevel(), abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5, stack);
        item.setThrower(by);
        return item;
    }

    /** An iron ingot thrown into a pool with mana becomes manasteel. */
    public static void infuse(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof ManaPoolBlockEntity pool)) throw new GameTestAssertException("No mana pool");
        pool.receiveMana(pool.getMaxMana());
        if (!pool.collideEntityItem(thrown(helper, p, new ItemStack(Items.IRON_INGOT)))) {
            throw new GameTestAssertException("The pool took no iron ingot (mana " + pool.getCurrentMana() + ")");
        }
    }

    /** A watered apothecary takes the first recipe's petals, then its seed makes the flower. */
    public static void brew(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof PetalApothecaryBlockEntity apothecary)) throw new GameTestAssertException("No apothecary");
        apothecary.setFluid(PetalApothecary.State.WATER);
        @SuppressWarnings("unchecked")
        RecipeType<PetalApothecaryRecipe> type = (RecipeType<PetalApothecaryRecipe>) BuiltInRegistries.RECIPE_TYPE.get(id("petal_apothecary"));
        PetalApothecaryRecipe recipe = helper.getLevel().getRecipeManager().getAllRecipesFor(type).getFirst().value();
        for (Ingredient in : recipe.getIngredients()) apothecary.collideEntityItem(thrown(helper, p, in.getItems()[0].copy()));
        apothecary.collideEntityItem(thrown(helper, p, recipe.getReagent().getItems()[0].copy()));
    }
}
