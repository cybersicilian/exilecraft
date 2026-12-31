package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.hollingsworth.arsnouveau.api.recipe.MultiRecipeWrapper;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.world.item.Item;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Wixie cauldron bodies of {@code WixieGameTest} (#1155); only loaded when Ars Nouveau is. */
public final class WixieChecks {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private WixieChecks() {}

    private static WixieCauldronTile cauldron(GameTestHelper helper) {
        helper.setBlock(AT, BlockRegistry.WIXIE_CAULDRON.get());
        if (helper.getBlockEntity(AT) instanceof WixieCauldronTile tile) return tile;
        throw new GameTestAssertException("No wixie cauldron at the test spot");
    }

    public static void expanded(GameTestHelper h) {
        var tile = cauldron(h);
        var level = h.getLevel();
        var owner = UUID.randomUUID();
        tile.setData(CompatAttachments.MACHINE_OWNER, owner);
        boolean square = false;
        for (var hand : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!GridShapedRecipe.expanded(hand.value()) || hand.value().isIncomplete()) continue;
            var recipe = (GridShapedRecipe) hand.value();
            var result = recipe.getResultItem(level.registryAccess());
            var base = new MultiRecipeWrapper();
            if (!Patterns.knows(level.getServer(), owner, hand.id())) {
                h.assertFalse(WixieAssemblies.add(tile, result, base).recipes.stream().anyMatch(r -> r.iRecipe == recipe),
                        "Unlearned Wixie recipe " + hand.id());
                Patterns.learn(level.getServer(), owner, hand.id());
            }
            var options = WixieAssemblies.add(tile, result, base);
            h.assertTrue(base.isEmpty(), "Shared Wixie cache changed");
            var choice = options.recipes.stream().filter(r -> r.iRecipe == recipe).findFirst().orElseThrow();
            var stock = new HashMap<Item, Integer>();
            for (var part : recipe.getIngredients())
                if (!part.isEmpty()) stock.merge(part.getItems()[0].getItem(), 1, Integer::sum);
            var needed = options.getItemsNeeded(stock, level, tile.getBlockPos(), choice);
            h.assertTrue(needed != null && needed.size() == stock.values().stream().mapToInt(n -> n).sum()
                    && ItemStack.matches(result, choice.outputStack), "Wrong Wixie batch " + hand.id());
            stock.merge(needed.getFirst().getItem(), -1, Integer::sum);
            h.assertTrue(options.getItemsNeeded(stock, level, tile.getBlockPos(), choice) == null, "Short Wixie stock");
            if (!square && recipe.getWidth() == 6 && recipe.getHeight() == 6) {
                h.assertTrue(tile.getRecipesForStack(result).recipes.stream().anyMatch(r -> r.iRecipe == recipe),
                        "6×6 missing from Wixie pedestal rotation");
                square = true;
            }
        }
        if (net.neoforged.fml.ModList.get().isLoaded("oritech")) h.assertTrue(square, "No 6×6 Wixie check");
        h.succeed();
    }

    /** A brewable vanilla potion gives the cauldron nothing to make; a shaped crafting result still does. */
    public static void craftsButNeverBrews(GameTestHelper helper) {
        WixieCauldronTile tile = cauldron(helper);
        if (!tile.getRecipesForStack(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)).isEmpty())
            throw new GameTestAssertException("The wixie cauldron offered to brew a potion");
        ItemStack crafted = helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .map(h -> h.value()).filter(r -> r instanceof ShapedRecipe && r.canCraftInDimensions(3, 3) && !r.isIncomplete())
                .map(r -> r.getResultItem(helper.getLevel().registryAccess())).filter(s -> !s.isEmpty())
                .findFirst().orElseThrow(() -> new GameTestAssertException("No shaped recipe loaded"));
        if (tile.getRecipesForStack(crafted).isEmpty())
            throw new GameTestAssertException("The wixie cauldron found no recipe for " + crafted);
        helper.succeed();
    }
}
