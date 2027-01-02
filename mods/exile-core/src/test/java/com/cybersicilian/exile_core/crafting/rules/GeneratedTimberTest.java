package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GeneratedTimberTest {
    private static final String DREAD = "iceandfire:dreadwood", CHIP = "createdieselgenerators:chip_wood";

    private static JsonObject swap(String to, String input) {
        var o = new JsonObject();
        o.addProperty("type", "moonlight:block_type_swap");
        o.addProperty("block_type", "minecraft:wood_type");
        o.addProperty("from", "minecraft:oak");
        o.addProperty("to", to);
        o.add("ingredient", ingredient(input));
        return o;
    }

    private static JsonObject grid(String result, String layout, JsonObject... inputs) {
        var r = new JsonObject();
        r.add("result", result(result, 1));
        r.addProperty("type", "minecraft:crafting_shaped");
        var keys = new JsonObject();
        for (int i = 0; i < inputs.length; i++) keys.add(String.valueOf((char) ('A' + i)), inputs[i]);
        r.add("key", keys);
        var rows = new JsonArray();
        for (String row : layout.split("/")) rows.add(row);
        r.add("pattern", rows);
        return r;
    }

    private static Map<String, JsonElement> fit(JsonObject source, boolean create, String... items) {
        Map<String, JsonElement> recipes = new LinkedHashMap<>();
        recipes.put("other:unrelated", source);
        WorkshopRecipes.apply(recipes, s -> s, Set.of(items)::contains, create);
        return recipes;
    }

    @Test void glassTableKeepsTheExactWoodAndTheFullGlassTop() {
        for (String finish : List.of("pewen", "stripped_pewen")) {
            String base = "everycomp:mcfur/alexscaves/" + finish;
            String glass = base + "_glass_table", coffee = base + "_coffee_table";
            String old = finish.startsWith("stripped") ? "stripped_oak" : "oak";
            var original = grid(glass, "A/B", swap("alexscaves:pewen", "mcwfurnitures:" + old + "_end_table"),
                    swap("alexscaves:pewen", "minecraft:glass"));
            original.add("neoforge:conditions", new JsonArray());
            original.getAsJsonObject("result").add("components", new JsonObject());
            var before = original.deepCopy();
            var built = fit(original, true, glass, coffee);
            assertEquals(2, built.size());
            for (var entry : built.entrySet()) {
                var r = entry.getValue().getAsJsonObject();
                var key = r.getAsJsonObject("key");
                assertEquals(entry.getKey().startsWith("other:"), key.has("X"));
                assertEquals("minecraft:glass", id(key.get("0")));
                assertEquals(coffee, id(key.get("1")));
                assertEquals(before.get("result"), r.get("result"));
                assertEquals(before.get("neoforge:conditions"), r.get("neoforge:conditions"));
            }
            assertEquals(before, original);
            assertEquals(1, fit(original, false, glass, coffee).size());
            assertEquals(Map.of("other:unrelated", before), fit(original, true, glass));
        }
    }

    @Test void acceptExistingEndTablesOnlyInTheSameFinish() {
        String base = "mcwfurnitures:birch";
        var source = grid(base + "_glass_table", "A/B", ingredient("minecraft:glass"), ingredient(base + "_end_table"));
        var table = fit(source, false, base + "_glass_table", base + "_coffee_table", base + "_end_table")
                .get("other:unrelated").getAsJsonObject();
        var keys = table.getAsJsonObject("key");
        assertEquals("#exile_core:seals", id(keys.get("X")));
        assertEquals("minecraft:glass", id(keys.get("0")));
        assertEquals(List.of(base + "_coffee_table", base + "_end_table"),
                keys.getAsJsonArray("1").asList().stream().map(FittedRecipes::id).toList());
    }

    @Test void keepUnrelatedTableBasesAndCustomBatchSizes() {
        String product = "mcwfurnitures:birch_glass_table", base = "mcwfurnitures:birch_coffee_table";
        var other = grid(product, "A/B", ingredient("minecraft:glass"), ingredient("other:birch_end_table"));
        assertEquals(Map.of("other:unrelated", other), fit(other, true, product, base));
        var batch = grid(product, "A/B", ingredient("minecraft:glass"), ingredient("mcwfurnitures:birch_end_table"));
        batch.add("result", result(product, 2));
        assertEquals(Map.of("other:unrelated", batch), fit(batch, true, product, base));
    }

    @Test void useRegisteredPicketsAndHatchesOnlyWhenTheOriginalChildIsMissing() {
        for (String wood : List.of(CHIP, DREAD)) {
            String suffix = wood.replace(':', '/');
            String fence = "everycomp:mcf/" + suffix + "_picket_fence";
            String door = "everycomp:mct/" + suffix + "_glass_trapdoor";
            var grid = grid("m:panel", "AB", swap(wood, "minecraft:oak_fence"), swap(wood, "minecraft:oak_trapdoor"));
            assertSame(grid, GeneratedTimber.complete(grid, s -> true));
            assertSame(grid, GeneratedTimber.complete(grid, s -> false));
            var output = GeneratedTimber.complete(grid, Set.of(fence, door)::contains).getAsJsonObject();
            assertEquals(fence, id(output.getAsJsonObject("key").get("A")));
            assertEquals(door, id(output.getAsJsonObject("key").get("B")));
        }
    }

    @Test void halfDrawersKeepChestAndRedstoneAndDoNotBecomeFullDrawers() {
        var frame = grid("everycomp:sd/iceandfire/dreadwood_half_drawers_1", "ABA/ACA/AAA",
                swap(DREAD, "minecraft:oak_slab"), ingredient("#c:dusts/resonium"), ingredient("#c:chests/wooden"));
        assertSame(frame, GeneratedTimber.complete(frame, s -> true));
        var result = GeneratedTimber.complete(frame, (DREAD + "_planks")::equals).getAsJsonObject();
        var key = result.getAsJsonObject("key");
        assertEquals(DREAD + "_planks", id(key.get("A")));
        assertEquals(PEG, id(key.get("a")));
        assertEquals("#c:dusts/resonium", id(key.get("B")));
        assertEquals("#c:chests/wooden", id(key.get("C")));
        assertEquals(List.of("ABa", "ACa", "AaA"), result.getAsJsonArray("pattern").asList().stream()
                .map(JsonElement::getAsString).toList());
        var jig = GeneratedTimber.complete(mechanical(frame), (DREAD + "_planks")::equals).getAsJsonObject();
        assertFalse(jig.getAsJsonObject("key").has("a"));
        assertEquals("AB ", text(jig.getAsJsonArray("pattern").get(0)));
    }

    @Test void aDreadwoodPathCutsABoardInsteadOfBorrowingAnOakSlab() {
        String path = "everycomp:mcp/iceandfire/dreadwood_planks_path";
        var source = new JsonObject();
        source.addProperty("type", "minecraft:crafting_shapeless");
        source.add("result", result(path, 3));
        var inputs = new JsonArray();
        inputs.add(swap(DREAD, "minecraft:oak_slab"));
        source.add("ingredients", inputs);
        var made = fit(source, true, path, DREAD + "_planks");
        assertEquals(2, made.size());
        var hand = made.get("other:unrelated").getAsJsonObject();
        assertEquals(List.of(DREAD + "_planks", PEG, SAW), hand.getAsJsonArray("ingredients").asList()
                .stream().map(FittedRecipes::id).toList());
        var saw = made.get("exile_core:workshop/other/unrelated").getAsJsonObject();
        assertEquals("create:cutting", text(saw.get("type")));
        assertEquals(6, saw.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals(DREAD + "_planks", id(saw.getAsJsonArray("ingredients").get(0)));
    }

    @Test void coilsKeepTheConductorAndOnlyThePoweredLineSharesWrapping() {
        for (String kind : List.of("copper", "electrum")) {
            String wire = "immersiveengineering:wirecoil_" + kind;
            var source = grid(wire + "_ins", "ABA/BCB/ABA", ingredient("#c:fabric_hemp"), ingredient(wire),
                    ingredient("#c:fabric_hemp"));
            source.add("result", result(wire + "_ins", 4));
            var pair = fit(source, true, wire + "_ins", "farmersdelight:canvas");
            assertEquals(2, pair.size());
            for (var entry : pair.entrySet()) {
                var batch = new WorkshopRecipes.Batch(entry.getValue().getAsJsonObject(), wire + "_ins",
                        "minecraft:crafting_shaped");
                assertEquals(4, batch.count);
                assertEquals(4, batch.parts.stream().filter(p -> id(p).equals(wire)).count());
                assertEquals(entry.getKey().startsWith("other:") ? 5 : 2,
                        batch.parts.stream().filter(p -> id(p).equals("farmersdelight:canvas")).count());
            }
            assertEquals(Map.of("other:unrelated", source), fit(source, true, wire + "_ins"));
        }
    }

    @Test void chairDyesKeepTheSeatAndTheTargetColour() {
        for (String height : List.of("chair", "floor_chair")) {
            var target = "interiors:light_blue_" + height;
            var source = new JsonObject();
            source.addProperty("type", "minecraft:crafting_shapeless");
            source.add("result", result(target, 1));
            var inputs = new JsonArray();
            inputs.add(ingredient("#c:light_blue_dyes"));
            inputs.add(ingredient("#interiors:" + height + "s"));
            source.add("ingredients", inputs);
            var pair = fit(source, true, target);
            assertEquals(1, pair.size());
            var changed = pair.get("other:unrelated").getAsJsonObject().getAsJsonArray("ingredients");
            assertEquals("#exile_core:finishes/light_blue", id(changed.get(0)));
            assertEquals(inputs.get(1), changed.get(1));
            assertEquals("#c:light_blue_dyes", id(inputs.get(0)));
        }
    }

    @Test void darkCherryDecorUsesLivingCherryAndPreservesTheProviderGate() {
        String sign = "supplementaries:vinery/way_sign_dark_cherry";
        var source = new JsonObject();
        source.addProperty("type", "minecraft:crafting_shapeless");
        source.add("result", result(sign, 2));
        source.add("neoforge:conditions", new JsonArray());
        var parts = new JsonArray();
        parts.add(swap("vinery:dark_cherry", "minecraft:oak_sign"));
        source.add("ingredients", parts);
        var r = fit(source, true, sign, "minecraft:cherry_sign").get("other:unrelated").getAsJsonObject();
        assertEquals(source.get("neoforge:conditions"), r.get("neoforge:conditions"));
        assertEquals("minecraft:cherry_sign", id(r.getAsJsonArray("ingredients").get(0)));
        assertEquals("#c:dyes/brown", id(r.getAsJsonArray("ingredients").get(1)));
        assertEquals(2, r.getAsJsonObject("result").get("count").getAsInt());
    }
}
