package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.multiblock.installation.Installation;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Run the production transforms in RecipeManagerRulesMixin order on local JSON, without starting a game. */
public final class Replay {
    private Replay() {}

    public static void main(String[] args) throws Exception {
        Path folder = Path.of(args[0]);
        var items = new HashSet<>(Files.readAllLines(folder.resolve("items")));
        Map<ResourceLocation, JsonElement> recipes = new LinkedHashMap<>();
        try (BufferedReader in = Files.newBufferedReader(folder.resolve("input"))) {
            for (String line; (line = in.readLine()) != null;) {
                int split = line.indexOf(' ');
                var id = ResourceLocation.parse(line.substring(0, split));
                recipes.put(id, ShelterUpgrades.upgrade(JsonParser.parseString(line.substring(split + 1)),
                        FittedRecipes.metalFastener(items.contains("satiscraftory:screws"))));
            }
        }
        ConstructionRecipes.apply(recipes, ResourceLocation::parse, items::contains, true);
        Installation.apply(recipes);
        WorkshopRecipes.apply(recipes, ResourceLocation::parse, items::contains, true);
        try (BufferedWriter out = Files.newBufferedWriter(folder.resolve("fitted"))) {
            for (var entry : recipes.entrySet()) {
                out.write(entry.getKey().toString());
                out.write(' ');
                out.write(entry.getValue().toString());
                out.newLine();
            }
        }
    }
}
