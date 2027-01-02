package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoneRecoveryTest {
    private static JsonObject rewritten(String type, String stock, String product, int units) {
        var source = JsonParser.parseString("""
                {"type":"%s","ingredient":{"tag":"%s"},"result":{"id":"%s","count":%d}}
                """.formatted(type, stock, product, units)).getAsJsonObject();
        if (!type.equals("minecraft:stonecutting")) {
            var inputs = new com.google.gson.JsonArray();
            inputs.add(source.remove("ingredient"));
            source.add("ingredients", inputs);
            var results = new com.google.gson.JsonArray();
            results.add(source.remove("result"));
            source.add("results", results);
        }
        var recipes = new HashMap<String, JsonElement>();
        recipes.put("test:any_name", source);
        WorkshopRecipes.apply(recipes, key -> key, ignored -> true, true);
        var out = recipes.get("test:any_name").getAsJsonObject();
        if (out.has("ingredient")) return out.getAsJsonObject("ingredient");
        var first = out.getAsJsonArray("ingredients").get(0);
        if (stock.startsWith("create:stone_types/")) {
            assertTrue(first.isJsonArray(), "An unwrapped tag difference decodes as a Create fluid");
            assertEquals(1, first.getAsJsonArray().size());
            return first.getAsJsonArray().get(0).getAsJsonObject();
        }
        return first.getAsJsonObject();
    }

    private static void whole(JsonObject ingredient, String tag) {
        assertEquals("neoforge:difference", ingredient.get("type").getAsString());
        assertEquals(tag, ingredient.getAsJsonObject("base").get("tag").getAsString());
        var excluded = ingredient.getAsJsonArray("subtracted").asList().stream()
                .map(v -> v.getAsJsonObject().get("tag").getAsString()).collect(Collectors.toSet());
        assertEquals(Set.of("minecraft:slabs", "minecraft:stairs", "minecraft:walls"), excluded);
    }

    @Test void aStairCannotReturnTheWholeBlockOrBothHalves() {
        for (String tag : List.of("create:stone_types/crimsite", "dndecor:stone_types/amethyst",
                "dndecor:dark_metal_decor",
                "dndesires:stone_types/breccia", "garnished:amber_remnant_blocks", "test:stone_types/example")) {
            whole(rewritten("minecraft:stonecutting", tag, "test:bricks", 1), tag);
            whole(rewritten("minecraft:stonecutting", tag, "test:brick_slab", 2), tag);
            assertEquals(tag, rewritten("minecraft:stonecutting", tag, "test:brick_slab", 1).get("tag").getAsString());
        }
    }

    @Test void onlyWholeProfilesCountForTheStoneRefund() {
        for (String type : List.of("create:crushing", "create:milling")) {
            String tag = "create:stone_types/diorite";
            whole(rewritten(type, tag, "minecraft:quartz", 1), tag);
            var raw = rewritten(type, "c:ores/iron", "create:crushed_raw_iron", 1);
            assertEquals("c:ores/iron", raw.get("tag").getAsString());
        }
    }

    @Test void decorativeCutsOnlyReturnPaidTimber() {
        var recipes = new HashMap<String, JsonElement>();
        recipes.put("test:rail", JsonParser.parseString("""
                {"type":"minecraft:crafting_shaped","pattern":["PPP","PSP","P P"],
                 "key":{"P":{"item":"meadow:pine_planks"},"S":{"item":"meadow:pine_slab"}},
                 "result":{"id":"meadow:pine_railing","count":8}}
                """));
        recipes.put("test:banister", JsonParser.parseString("""
                {"type":"minecraft:crafting_shaped","pattern":["SPS","SPS"],
                 "key":{"S":{"item":"minecraft:stick"},"P":{"item":"test:pine_slab"}},
                 "result":{"id":"test:pine_banister","count":4}}
                """));
        recipes.put("test:whole", JsonParser.parseString("""
                {"type":"minecraft:crafting_shaped","pattern":["SPS","SPS"],
                 "key":{"S":{"item":"minecraft:stick"},"P":{"item":"test:pine_planks"}},
                 "result":{"id":"test:pine_railing","count":4}}
                """));
        recipes.put("test:roof", JsonParser.parseString("""
                {"type":"minecraft:crafting_shaped","pattern":["SS","PP"],
                 "key":{"P":[{"item":"test:pine_planks"}],"S":[{"item":"test:pine_slab"}]},
                 "result":{"id":"test:pine_shingles","count":4}}
                """));
        recipes.put("test:clay", JsonParser.parseString("""
                {"type":"minecraft:crafting_shaped","pattern":["WT","TW"],
                 "key":{"T":{"item":"test:terracotta_shingles"},"W":{"tag":"test:wooden_shingles"}},
                 "result":{"id":"test:patchwork_shingles","count":4}}
                """));
        ConstructionRecipes.apply(recipes, key -> key, ignored -> true, true);
        WorkshopRecipes.apply(recipes, key -> key, ignored -> true, true);
        assertEquals(2, count(recipes.get("test:rail")));
        assertEquals(2, count(recipes.get("test:banister")));
        assertEquals(4, count(recipes.get("test:whole")));
        assertEquals(3, count(recipes.get("test:roof")));
        assertEquals(4, count(recipes.get("test:clay")));
    }

    @Test void twoSlabsPayForTwoLengthsWithEitherRodTagOrAStick() {
        for (String rod : List.of("minecraft:stick", "#c:rods/wooden", "#c:rods/wood")) {
            var recipes = new HashMap<String, JsonElement>();
            var recipe = JsonParser.parseString("""
                    {"type":"minecraft:crafting_shaped","pattern":["PP","SS","JJ"],
                     "key":{"P":{"item":"test:pine_slab"}},"result":{"id":"test:pine_railing","count":4}}
                    """).getAsJsonObject();
            var key = recipe.getAsJsonObject("key");
            key.add("S", FittedRecipes.ingredient(rod));
            key.add("J", FittedRecipes.ingredient(FittedRecipes.PEG));
            recipes.put("test:rail", recipe);
            WorkshopRecipes.apply(recipes, k -> k, ignored -> true, true);
            assertEquals(2, count(recipes.get("test:rail")), rod);
        }
    }

    private static int count(JsonElement recipe) {
        return recipe.getAsJsonObject().getAsJsonObject("result").get("count").getAsInt();
    }

    @Test void aPartialProviderStillKeepsItsRegisteredFinishes() {
        String source = """
                {"type":"garnished:red_dye_blowing","ingredients":[{"item":"test:plain"}],
                 "results":[{"item":{"id":"test:red"},"count":1}]}
                """;
        var recipes = new HashMap<String, JsonElement>();
        recipes.put("example:unknown_id", JsonParser.parseString(source));
        recipes.put("example:legacy", JsonParser.parseString(source.replace("test:red", "test:absent")));
        WorkshopRecipes.apply(recipes, key -> key, "test:red"::equals, true);
        assertEquals(Set.of("example:unknown_id"), recipes.keySet());
        assertEquals(JsonParser.parseString(source), recipes.get("example:unknown_id"));
    }
}
