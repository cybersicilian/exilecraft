package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.recipes.Patterns;
import io.github.stainlessstasis.manifold.research.ManifoldResearch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Manifold's research writes its unlocks into the Ledger's learned patterns (#1145, docs/simulation-engine.md
 * "Research"): a finished technology's every unlock becomes a pattern the whole world knows
 * ({@link Patterns#learnWorld}), so every character's crafters may run it, offline or not. An unlock names a recipe
 * id; one that names no recipe is read as an item id (MineTorio's own format names items) and teaches every hand
 * recipe making that item.
 */
public final class ManifoldResearchUnlocks {
    private ManifoldResearchUnlocks() {}

    public static void install() {
        ManifoldResearch.install((server, id, technology) -> technology.unlocks().forEach(u -> teach(server, u)));
    }

    static void teach(MinecraftServer server, ResourceLocation unlock) {
        for (ResourceLocation recipe : recipes(server, unlock)) Patterns.learnWorld(server, recipe);
    }

    /** The recipes an unlock names: the recipe by that id, else every hand (crafting) recipe whose result is that item. */
    static List<ResourceLocation> recipes(MinecraftServer server, ResourceLocation unlock) {
        if (server.getRecipeManager().byKey(unlock).isPresent()) return List.of(unlock);
        List<ResourceLocation> found = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            var result = holder.value().getResultItem(server.registryAccess());
            if (!result.isEmpty() && BuiltInRegistries.ITEM.getKey(result.getItem()).equals(unlock)) found.add(holder.id());
        }
        return found;
    }
}
