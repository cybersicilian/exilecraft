package com.cybersicilian.exile_core.chemistry;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;

/** Snapshot the loaded manager after conditions, replacements, tag expansion and dynamic registration. */
final class ChemistrySnapshot {
    private ChemistrySnapshot() {}

    /** Exercise the actual smithing implementation, including replacement of an old trim. */
    private static JsonObject trims(ServerLevel level, SmithingTrimRecipe recipe, Gson gson) {
        var results = new JsonObject();
        var registry = level.registryAccess();
        var patterns = registry.lookupOrThrow(Registries.TRIM_PATTERN).listElements().toList();
        var materials = registry.lookupOrThrow(Registries.TRIM_MATERIAL).listElements().toList();
        for (var pattern : patterns) {
            var template = new ItemStack(pattern.value().templateItem());
            if (!recipe.isTemplateIngredient(template)) continue;
            var bases = new JsonObject();
            results.add(BuiltInRegistries.ITEM.getKey(template.getItem()).toString(), bases);
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.TRIMMABLE_ARMOR)) {
                var base = new ItemStack(holder);
                if (!recipe.isBaseIngredient(base)) continue;
                ItemStack previous = ItemStack.EMPTY;
                var samples = new JsonObject();
                bases.add(BuiltInRegistries.ITEM.getKey(base.getItem()).toString(), samples);
                for (var material : materials) {
                    var addition = new ItemStack(material.value().ingredient());
                    if (!recipe.isAdditionIngredient(addition)) continue;
                    var input = new SmithingRecipeInput(template, base, addition);
                    if (!recipe.matches(input, level)) continue;
                    var output = recipe.assemble(input, registry);
                    if (output.getCount() != 1 || !output.is(base.getItem())) continue;
                    var trim = output.get(DataComponents.TRIM);
                    if (trim == null || !trim.hasPatternAndMaterial(pattern, material)) continue;
                    var counts = ElementCounts.of(output);
                    if (counts.isEmpty()) continue;
                    // Verify replacement against a fresh application. Hiding a trim
                    // changes only its display, never the material it contributes.
                    if (!previous.isEmpty()) {
                        var replace = new SmithingRecipeInput(template, previous, addition);
                        if (!recipe.matches(replace, level)) continue;
                        var changed = recipe.assemble(replace, registry);
                        if (!ItemStack.matches(changed, output)) continue;
                    }
                    output.set(DataComponents.TRIM, new ArmorTrim(material, pattern, false));
                    if (!ElementCounts.of(output).equals(counts)) continue;
                    previous = output;
                    samples.add(BuiltInRegistries.ITEM.getKey(addition.getItem()).toString(),
                            gson.toJsonTree(counts));
                }
            }
        }
        return results;
    }

    static int write(ServerLevel level) {
        var gson = new Gson();
        var root = new JsonObject();
        var items = new JsonObject();
        var resolved = new JsonObject();
        var remainders = new JsonObject();
        var recipes = new JsonObject();
        Map<String, List<String>> tags = new TreeMap<>();
        int missing = 0;
        var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (var item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            var key = BuiltInRegistries.ITEM.getKey(item).toString();
            var stack = new ItemStack(item);
            items.add(key, gson.toJsonTree(MakeupData.of(item).elements()));
            var counts = ElementCounts.of(stack);
            resolved.add(key, gson.toJsonTree(counts));
            if (counts.isEmpty()) missing++;
            stack.getTags().forEach(tag -> tags.computeIfAbsent(tag.location().toString(),
                    ignored -> new ArrayList<>()).add(key));
            try {
                if (stack.hasCraftingRemainingItem()) {
                    var back = stack.getCraftingRemainingItem();
                    if (!back.isEmpty()) remainders.add(key, ItemStack.CODEC.encodeStart(ops, back).getOrThrow());
                }
            } catch (RuntimeException error) {
                remainders.add(key, unsupported(error));
            }
        }
        var trimResults = new JsonObject();
        var loaded = level.getRecipeManager().getRecipes();
        for (var holder : loaded) {
            var id = holder.id().toString();
            try {
                if (holder.value() instanceof SmithingTrimRecipe recipe) {
                    trimResults.add(id, trims(level, recipe, gson));
                }
                recipes.add(id, Recipe.CODEC.encodeStart(ops, holder.value()).getOrThrow());
            } catch (RuntimeException error) {
                recipes.add(id, unsupported(error));
            }
        }
        root.addProperty("itemCount", BuiltInRegistries.ITEM.size() - 1);
        root.addProperty("recipeCount", loaded.size());
        root.add("items", items);
        root.add("resolved", resolved);
        root.add("recipes", recipes);
        root.add("trims", trimResults);
        root.add("tags", gson.toJsonTree(tags));
        root.add("remainders", remainders);
        var file = Path.of("exile-chemistry.json");
        try (var writer = Files.newBufferedWriter(file)) {
            gson.toJson(root, writer);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot write " + file.toAbsolutePath(), error);
        }
        return missing;
    }

    private static JsonObject unsupported(RuntimeException error) {
        var row = new JsonObject();
        row.addProperty("encodingError", error.getClass().getName());
        return row;
    }
}
