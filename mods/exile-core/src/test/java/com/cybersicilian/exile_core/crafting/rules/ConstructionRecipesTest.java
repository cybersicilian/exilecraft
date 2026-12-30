package com.cybersicilian.exile_core.crafting.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConstructionRecipesTest {
    private final Map<String, JsonElement> recipes = new HashMap<>();

    private JsonObject add(String key, String json) {
        JsonObject r = JsonParser.parseString(json).getAsJsonObject();
        recipes.put(key, r);
        return r;
    }

    private JsonObject at(String key) { return recipes.get(key).getAsJsonObject(); }

    private void apply(boolean create) { ConstructionRecipes.apply(recipes, s -> s, s -> true, create); }

    @Test void providerTagsAndConditionsSurviveWithOnePaidHandAndOnePoweredRoute() {
        JsonObject stairs = add("a:irregular", """
                {"type":"minecraft:crafting_shaped","neoforge:conditions":[{"type":"test:season"}],
                 "pattern":["x  ","xx ","xxx"],"key":{"x":{"tag":"a:fan_palm_planks"}},
                 "result":{"id":"a:fan_palm_stairs","count":4}}
                """);
        add("other:shortcut", """
                {"type":"minecraft:stonecutting","ingredient":{"item":"a:log"},"result":{"id":"a:fan_palm_stairs"}}
                """);
        add("other:cheap", """
                {"type":"create:cutting","ingredients":[{"item":"a:stick"}],"results":[{"id":"a:fan_palm_stairs","count":8}]}
                """);
        apply(true);
        assertEquals(2, recipes.size());
        var hand = at("a:irregular");
        assertEquals("exile_core:wooden_frame", FittedRecipes.id(hand.getAsJsonObject("key").get("F")));
        assertEquals("exile_core:wooden_peg", FittedRecipes.id(hand.getAsJsonObject("key").get("J")));
        assertEquals(4, hand.getAsJsonObject("result").get("count").getAsInt());
        var saw = at("exile_core:joinery/saw/a/fan_palm_stairs");
        assertEquals(stairs.get("neoforge:conditions"), saw.get("neoforge:conditions"));
        assertEquals("#a:fan_palm_planks", FittedRecipes.id(saw.getAsJsonArray("ingredients").get(0)));
        assertEquals(1, saw.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());
    }

    @Test void paintedAcaciaIsSawnSoTheChiselCanStillCarveBowls() {
        for (boolean create : new boolean[]{false, true}) {
            recipes.clear();
            add("slab", """
                    {"type":"minecraft:crafting_shaped","pattern":["###"],
                     "key":{"#":{"item":"mowziesmobs:painted_acacia"}},
                     "result":{"id":"mowziesmobs:painted_acacia_slab"}}
                    """);
            apply(create);
            var hand = at("slab");
            var inputs = hand.getAsJsonArray("ingredients");
            assertEquals(3, inputs.size());
            assertEquals("#exile_core:tools/saws", FittedRecipes.id(inputs.get(2)));
            assertEquals(4, hand.getAsJsonObject("result").get("count").getAsInt());
            String saw = "exile_core:joinery/saw/mowziesmobs/painted_acacia_slab";
            assertEquals(create, recipes.containsKey(saw));
            if (create) assertEquals(2, at(saw).getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());
        }
    }

    @Test void woodenAndClayShinglesFollowTheirMaterialsWithAndWithoutCreate() {
        for (boolean create : new boolean[] {false, true}) {
            recipes.clear();
            for (String kind : new String[] {"oak", "patchwork", "terracotta"}) {
                String id = "hearth_and_timber:" + kind + "_shingle";
                add(kind + "_slab", """
                        {"type":"minecraft:crafting_shaped","pattern":["xxx"],"key":{"x":{"item":"%s"}},
                         "result":{"id":"%s","count":6}}
                        """.formatted(id + "s", id + "_slab"));
                add(kind + "_cut", """
                        {"type":"minecraft:stonecutting","ingredient":{"item":"%s"},"result":{"id":"%s","count":2}}
                        """.formatted(id + "s", id + "_slab"));
                add(kind + "_stairs", """
                        {"type":"minecraft:crafting_shaped","pattern":["x  ","xx ","xxx"],"key":{"x":{"item":"%s"}},
                         "result":{"id":"%s","count":4}}
                        """.formatted(id + "s", id + "_stairs"));
            }
            apply(create);
            String saw = "exile_core:joinery/saw/hearth_and_timber/";
            assertFalse(recipes.containsKey("oak_cut"));
            assertEquals(create, recipes.containsKey(saw + "oak_shingle_slab"));
            assertEquals(create, recipes.containsKey(saw + "oak_shingle_stairs"));
            assertTrue(at("oak_stairs").getAsJsonObject("key").has("F"));
            for (String kind : new String[] {"patchwork", "terracotta"}) {
                assertEquals("minecraft:stonecutting", at(kind + "_cut").get("type").getAsString());
                for (String part : new String[] {"slab", "stairs"}) {
                    var bill = at(kind + "_" + part).getAsJsonArray("ingredients");
                    assertEquals("#exile_core:tools/chisels", FittedRecipes.id(bill.get(bill.size() - 1)));
                    assertFalse(recipes.containsKey(saw + kind + "_shingle_" + part));
                }
            }
        }
    }

    @Test void stoneOnlyProviderRetainsItsFinishAndRecutsRequireFinishedStairs() {
        add("stone:stairs", """
                {"type":"minecraft:stonecutting","ingredient":{"item":"minecraft:stone"},"result":{"id":"stone:paver_stairs"}}
                """);
        add("stone:slab", """
                {"type":"minecraft:stonecutting","ingredient":{"item":"minecraft:stone"},"result":{"id":"stone:paver_slab","count":2}}
                """);
        add("minecraft:oak", """
                {"type":"minecraft:crafting_shaped","pattern":["x  ","xx ","xxx"],"key":{"x":{"item":"minecraft:oak_planks"}},
                 "result":{"id":"minecraft:oak_stairs"}}
                """);
        add("minecraft:brick", """
                {"type":"minecraft:crafting_shaped","pattern":["x  ","xx ","xxx"],"key":{"x":{"item":"minecraft:bricks"}},
                 "result":{"id":"minecraft:brick_stairs"}}
                """);
        add("mcw:style", """
                {"type":"minecraft:stonecutting","ingredient":{"item":"minecraft:bricks"},"result":{"id":"mcwstairs:brick_loft_stairs"}}
                """);
        apply(false);
        assertEquals(5, recipes.size());
        assertEquals("minecraft:brick_stairs", FittedRecipes.id(at("mcw:style").get("ingredient")));
        var materials = at("stone:stairs").getAsJsonArray("ingredients");
        assertEquals(7, materials.size());
        assertEquals("stone:paver_slab", FittedRecipes.id(materials.get(0)));
        assertEquals("#exile_core:tools/chisels", FittedRecipes.id(materials.get(6)));
        assertEquals("minecraft:stonecutting", at("stone:slab").get("type").getAsString());
    }
}
