package com.cybersicilian.exile_core.crafting;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/** Server-thread crafting grids and synchronous batches. A plain recipe has to consume the first occupied cell somewhere.
 * Keep all special recipes, subclasses and custom predicates in their original order. Never
 * reuse a match, output or quantity across a spend, refill, tool break or station change. */
final class BatchRecipes {
    private final RackIndex<Item, RecipeHolder<CraftingRecipe>> index = new RackIndex<>();

    void clear() { index.clear(); }

    List<RecipeHolder<CraftingRecipe>> candidates(Level level, Item first) {
        var manager = level.getRecipeManager();
        return index.get(manager.getRecipes(), first, () -> manager.getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(h -> possible(h.value(), first)).toList());
    }

    private static boolean possible(CraftingRecipe recipe, Item first) {
        if (recipe.getClass() != ShapedRecipe.class && recipe.getClass() != ShapelessRecipe.class) return true;
        for (var ingredient : recipe.getIngredients()) {
            if (ingredient.isCustom()) return true;
            for (var option : ingredient.getItems()) if (option.is(first)) return true;
        }
        return false;
    }

    RecipeHolder<CraftingRecipe> match(CraftingStumpBlockEntity station, CraftingInput input) {
        return match(station.getLevel(), station.station(), input);
    }

    RecipeHolder<CraftingRecipe> match(Level level, ResourceLocation owner, CraftingInput input) {
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            // pick ranks by ownership, specificity, then unique id. Vanilla's description sort is unnecessary.
            var matches = candidates(level, stack.getItem()).stream()
                    .filter(h -> h.value().matches(input, level)).toList();
            return StationAssignments.INSTANCE.pick(owner, matches, level.registryAccess());
        }
        return null;
    }
}
