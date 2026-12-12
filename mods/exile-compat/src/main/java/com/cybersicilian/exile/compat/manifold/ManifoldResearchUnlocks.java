package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.food.kitchen.KitchenRecipes;
import com.cybersicilian.exile_core.ledger.ResearchPage;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import io.github.stainlessstasis.manifold.research.ManifoldResearch;
import io.github.stainlessstasis.manifold.research.ManifoldTechnologies;
import io.github.stainlessstasis.manifold.research.ResearchQueue;
import io.github.stainlessstasis.manifold.research.Technology;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * recipe making that item. Also installs Exile Core's {@link ResearchPage.Service} (#3256) so players view the tree,
 * queue technologies and watch units rise in the Ledger without operator commands.
 */
public final class ManifoldResearchUnlocks {
    private ManifoldResearchUnlocks() {}

    public static void install() {
        ManifoldResearch.install((server, id, technology) -> technology.unlocks().forEach(u -> teach(server, u)));
        ResearchPage.install(new ResearchPage.Service() {
            @Override
            public ResearchPage read(MinecraftServer server) {
                return snapshot(server);
            }

            @Override
            public boolean enqueue(MinecraftServer server, ResourceLocation id) {
                return !ManifoldResearch.get(server).enqueue(server, id).isEmpty();
            }

            @Override
            public boolean dequeue(MinecraftServer server, ResourceLocation id) {
                return ManifoldResearch.get(server).dequeue(server, id);
            }
        });
    }

    /** Builds the Ledger's Research page snapshot from Manifold's loaded tree and saved queue state. */
    static ResearchPage snapshot(MinecraftServer server) {
        ResearchQueue state = ManifoldResearch.get(server).state();
        List<ResourceLocation> rawQueue = state.queue();
        Map<ResourceLocation, Integer> queuePos = new LinkedHashMap<>();
        List<String> queueIds = new ArrayList<>(rawQueue.size());
        for (int i = 0; i < rawQueue.size(); i++) {
            queuePos.put(rawQueue.get(i), i);
            queueIds.add(rawQueue.get(i).toString());
        }
        ResourceLocation headId = state.head(ManifoldTechnologies::get);
        Map<String, Integer> bank = new LinkedHashMap<>();
        state.bank().entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.comparingByKey((a, b) -> a.toString().compareTo(b.toString())))
                .forEach(e -> bank.put(e.getKey().toString(), e.getValue()));
        List<ResearchPage.Tech> techs = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Technology> e : ManifoldTechnologies.all().entrySet()) {
            ResourceLocation id = e.getKey();
            Technology t = e.getValue();
            boolean done = state.isDone(id);
            int units = done ? t.count() : state.units(id);
            List<ResearchPage.Kit> kits = new ArrayList<>(t.ingredients().size());
            for (Technology.Kit k : t.ingredients()) kits.add(new ResearchPage.Kit(k.item().toString(), k.count()));
            List<String> prereqs = new ArrayList<>(t.prerequisites().size());
            for (ResourceLocation p : t.prerequisites()) prereqs.add(p.toString());
            List<String> unlocks = new ArrayList<>(Math.min(ResearchPage.UNLOCKS_SHOWN, t.unlocks().size()));
            for (int i = 0; i < t.unlocks().size() && i < ResearchPage.UNLOCKS_SHOWN; i++) {
                unlocks.add(t.unlocks().get(i).toString());
            }
            techs.add(new ResearchPage.Tech(
                    id.toString(),
                    ResearchPage.actOf(id, t.order()),
                    kits,
                    t.count(),
                    units,
                    done,
                    queuePos.getOrDefault(id, -1),
                    prereqs,
                    unlocks,
                    t.unlocks().size(),
                    t.order()));
        }
        return new ResearchPage(techs, queueIds, headId == null ? "" : headId.toString(), bank);
    }

    static void teach(MinecraftServer server, ResourceLocation unlock) {
        for (ResourceLocation recipe : recipes(server, unlock)) Patterns.learnWorld(server, recipe);
    }

    /**
     * The recipes and patterns an unlock teaches: any hand crafting recipe by that id or making that item, plus any
     * kitchen dish named by recipe id, result item, or pattern id (#3326).
     */
    static List<ResourceLocation> recipes(MinecraftServer server, ResourceLocation unlock) {
        List<ResourceLocation> found = new ArrayList<>();
        if (server.getRecipeManager().byKey(unlock).isPresent()) found.add(unlock);
        else {
            for (RecipeHolder<CraftingRecipe> holder : server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                var result = holder.value().getResultItem(server.registryAccess());
                if (!result.isEmpty() && BuiltInRegistries.ITEM.getKey(result.getItem()).equals(unlock)) found.add(holder.id());
            }
        }
        for (WorkshopRecipes.Recipe k : KitchenRecipes.INSTANCE.all()) {
            if (k.id().equals(unlock) || unlock.equals(k.pattern())
                    || BuiltInRegistries.ITEM.getKey(k.result().getItem()).equals(unlock)) {
                found.add(k.pattern() != null ? k.pattern() : k.id());
            }
        }
        return found;
    }
}
