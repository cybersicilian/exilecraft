package io.github.stainlessstasis.manifold.recipe;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManifoldMachineRecipes extends SimplePreparableReloadListener<Map<ResourceLocation, MachineRecipe>> {
    public static final String PATH = "machine_recipes";
    private static Map<ResourceLocation, MachineRecipe> RECIPES = Map.of();

    @Override
    protected @NotNull Map<ResourceLocation, MachineRecipe> prepare(ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, MachineRecipe> loaded = new HashMap<>();

        resourceManager.listResources(PATH, path -> path.getPath().endsWith(".json"))
                .forEach((fileLocation, resource) -> {
                    ResourceLocation recipeId = trimToRecipeId(fileLocation);
                    try (var reader = resource.openAsReader()) {
                        JsonElement json = GsonHelper.parse(reader);
                        MachineRecipe recipe = MachineRecipe.Data.CODEC.parse(JsonOps.INSTANCE, json)
                                .getOrThrow(msg -> new IllegalStateException("Failed to parse " + recipeId + ": " + msg))
                                .withId(recipeId);
                        loaded.put(recipeId, recipe);
                    } catch (Exception e) {
                        Manifold.LOGGER.error("Skipping invalid machine recipe {}: {}", fileLocation, e.getMessage());
                    }
                });

        return loaded;
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, MachineRecipe> loaded, @NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
        RECIPES = Map.copyOf(loaded);
        Manifold.LOGGER.info("ManifoldRecipes loaded {} recipes", RECIPES.size());
    }

    private static ResourceLocation trimToRecipeId(ResourceLocation fileLocation) {
        String path = fileLocation.getPath();
        String trimmed = path.substring(PATH.length() + 1, path.length() - ".json".length());
        return ResourceLocation.fromNamespaceAndPath(fileLocation.getNamespace(), trimmed);
    }

    public static @Nullable MachineRecipe get(ResourceLocation id) {
        return RECIPES.get(id);
    }

    public static Map<ResourceLocation, MachineRecipe> allRecipes() {
        return RECIPES;
    }

    public static List<MachineRecipe> recipesForMachineType(ResourceLocation machineType) {
        return RECIPES.values().stream().filter(r -> r.machineType().equals(machineType)).toList();
    }
}