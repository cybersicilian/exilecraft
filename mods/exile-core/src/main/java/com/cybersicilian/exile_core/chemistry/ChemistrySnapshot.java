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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

/** Snapshot the loaded manager after conditions, replacements, tag expansion and dynamic registration. */
final class ChemistrySnapshot {
    private ChemistrySnapshot() {}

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
        var loaded = level.getRecipeManager().getRecipes();
        for (var holder : loaded) {
            var id = holder.id().toString();
            try {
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
