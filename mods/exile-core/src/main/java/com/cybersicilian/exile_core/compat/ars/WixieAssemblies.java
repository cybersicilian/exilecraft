package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.crafting.AssemblyStock;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.hollingsworth.arsnouveau.api.recipe.MultiRecipeWrapper;
import com.hollingsworth.arsnouveau.api.recipe.SingleRecipe;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/** Ars enumerates only shapes that fit inside 3×3. Its worker already fetches a flat list of units. */
public final class WixieAssemblies extends MultiRecipeWrapper {
    private WixieAssemblies() {}

    public static MultiRecipeWrapper add(WixieCauldronTile pot, ItemStack sample, MultiRecipeWrapper ordinary) {
        if (!(pot.getLevel() instanceof ServerLevel level)) return ordinary;
        // Ars caches by item, globally. Never put a learned recipe in another summoner's cache.
        WixieAssemblies combined = null;
        for (var id : Patterns.forOutput(level, sample.getItem())) {
            var holder = level.getRecipeManager().byKey(id).orElse(null);
            if (holder == null || !GridShapedRecipe.expanded(holder.value()) || holder.value().isIncomplete()
                    || !MachineRuns.mayRun(pot, holder)) continue;
            var recipe = holder.value();
            if (combined == null) {
                combined = new WixieAssemblies();
                combined.recipes.addAll(ordinary.recipes);
            }
            var parts = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
            combined.addRecipe(parts, recipe.getResultItem(level.registryAccess()), recipe);
        }
        return combined == null ? ordinary : combined;
    }

    @Override @Nullable
    public List<ItemStack> getItemsNeeded(Map<Item, Integer> inventory, Level world, BlockPos pos, SingleRecipe recipe) {
        if (recipe.iRecipe == null || !GridShapedRecipe.expanded(recipe.iRecipe))
            return super.getItemsNeeded(inventory, world, pos, recipe);
        var stock = inventory.keySet().stream().map(ItemStack::new).toList();
        int[] slots = AssemblyStock.assign(recipe.recipeIngredients, stock, s -> inventory.get(s.getItem()), Ingredient::test);
        if (slots.length == 0) return null;
        var units = new ArrayList<ItemStack>(slots.length);
        for (int slot : slots) units.add(stock.get(slot).copy());
        return units;
    }
}
