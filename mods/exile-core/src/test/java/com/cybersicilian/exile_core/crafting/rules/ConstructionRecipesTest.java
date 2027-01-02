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

    @Test void aSawCutsOneLogButTheDrivenGridKeepsBothFinishesOfALogStair() {
        for (boolean create : new boolean[]{false, true}) {
            recipes.clear();
            var compact = add("trees:compact", """
                    {"type":"minecraft:crafting_shaped","pattern":["A  ","AA ","AAA"],
                     "key":{"A":{"type":"moonlight:block_type_swap","block_type":"minecraft:wood_type",
                     "from":"minecraft:oak","to":"trees:cedar","ingredient":{"item":"minecraft:stripped_oak_log"}}},
                     "result":{"id":"everycomp:mws/trees/cedar_compact_stairs","count":6}}
                    """);
            add("trees:loft", """
                    {"type":"minecraft:crafting_shaped","pattern":["A  "," A ","  A"],
                     "key":{"A":{"item":"minecraft:stripped_oak_log"}},
                     "result":{"id":"mcwstairs:oak_loft_stairs","count":3}}
                    """);
            var bulk = add("trees:bulk", """
                    {"type":"minecraft:crafting_shaped","pattern":["A  ","BA ","BBA"],
                     "neoforge:conditions":[{"type":"test:season"}],
                     "key":{"A":{"item":"minecraft:stripped_oak_log"},"B":{"item":"minecraft:oak_log"}},
                     "result":{"id":"mcwstairs:oak_bulk_stairs","count":6}}
                    """);
            if (create) add("cheap", """
                    {"type":"create:cutting","ingredients":[{"item":"minecraft:oak_log"}],
                     "results":[{"id":"mcwstairs:oak_bulk_stairs","count":6}]}
                    """);
            apply(create);
            assertEquals(create ? 6 : 3, recipes.size());
            assertEquals(4, at("trees:compact").getAsJsonObject("result").get("count").getAsInt());
            assertEquals(6, at("trees:compact").get("pattern").toString().chars().filter(c -> c == 'A').count());
            assertEquals(4, at("trees:bulk").getAsJsonObject("result").get("count").getAsInt());
            assertEquals(3, at("trees:loft").getAsJsonObject("result").get("count").getAsInt());
            if (!create) continue;
            String saw = "exile_core:joinery/saw/";
            assertTrue(recipes.containsKey(saw + "mcwstairs/oak_loft_stairs"));
            assertFalse(recipes.containsKey(saw + "mcwstairs/oak_bulk_stairs"));
            assertFalse(recipes.containsKey("cheap"));
            var cut = at(saw + "everycomp/mws/trees/cedar_compact_stairs");
            assertEquals(compact.getAsJsonObject("key").get("A"), cut.getAsJsonArray("ingredients").get(0));
            assertEquals(1, cut.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());
            assertEquals(50, cut.get("processing_time").getAsInt());
            var crafter = at("exile_core:joinery/assembly/mcwstairs/oak_bulk_stairs");
            assertEquals("create:mechanical_crafting", crafter.get("type").getAsString());
            assertFalse(crafter.get("accept_mirrored").getAsBoolean());
            for (String field : new String[]{"key", "pattern", "neoforge:conditions", "result"})
                assertEquals(bulk.get(field), crafter.get(field));
            assertEquals("minecraft:crafting_shaped", bulk.get("type").getAsString());
        }
    }

    @Test void machineryReplacesFenceFastenersButNeverTheIronwork() {
        var mesh = add("test:mesh", """
                {"type":"minecraft:crafting_shaped","pattern":["pip","pip"],
                 "key":{"p":{"tag":"c:plates/iron"},"i":{"item":"minecraft:string"}},
                 "result":{"id":"createdeco:iron_mesh_fence","count":16}}
                """);
        var wired = add("test:wired", """
                {"type":"minecraft:crafting_shaped","pattern":["aba","aca"],
                 "key":{"a":{"item":"minecraft:stick"},"b":{"item":"minecraft:iron_bars"},
                        "c":{"item":"minecraft:oak_log"}},
                 "result":{"id":"mcwfences:oak_wired_fence","count":3}}
                """);
        apply(true);
        assertEquals(4, recipes.size());
        for (var source : new JsonObject[]{mesh, wired}) {
            boolean metal = source == mesh;
            String product = FittedRecipes.id(source.get("result"));
            var hand = at(metal ? "test:mesh" : "test:wired");
            String fitting = metal ? "#c:screws" : "exile_core:wooden_peg";
            assertEquals(2, slots(hand, fitting));
            var powered = at("exile_core:joinery/assembly/" + product.replace(':', '/'));
            assertEquals(source.get("pattern"), powered.get("pattern"));
            assertEquals(source.get("key"), powered.get("key"));
            assertEquals(hand.get("result"), powered.get("result"));
            assertEquals(metal ? 4 : 3, powered.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    private static int slots(JsonObject recipe, String part) {
        var key = recipe.getAsJsonObject("key");
        int count = 0;
        for (var row : recipe.getAsJsonArray("pattern")) {
            for (char symbol : row.getAsString().toCharArray()) {
                if (part.equals(FittedRecipes.id(key.get(String.valueOf(symbol))))) count++;
            }
        }
        return count;
    }

    @Test void metalLeavesPayForBothPivotsAndOneLever() {
        for (boolean screws : new boolean[]{true, false}) {
            recipes.clear();
            var door = add("door", """
                    {"type":"minecraft:crafting_shaped","pattern":["ii","ii","ii"],
                     "key":{"i":{"tag":"c:ingots/steel"}},"result":{"id":"test:steel_door","count":3}}
                    """);
            recipes.put("door", ShelterUpgrades.upgrade(door, FittedRecipes.metalFastener(screws)));
            add("hatch", """
                    {"type":"minecraft:crafting_shaped","pattern":["ii","ii"],
                     "key":{"i":{"item":"create:iron_sheet"}},"result":{"id":"test:steel_trapdoor"}}
                    """);
            add("gate", """
                    {"type":"minecraft:crafting_shaped","pattern":["rir","rir"],
                     "key":{"i":{"tag":"c:ingots/aluminum"},"r":{"tag":"c:rods/aluminum"}},
                     "result":{"id":"test:alu_fence_gate"}}
                    """);
            ConstructionRecipes.apply(recipes, s -> s, s -> screws || !s.equals("satiscraftory:screws"), false);
            String fitting = screws ? "#c:screws" : "minecraft:iron_nugget";
            for (String name : new String[]{"door", "hatch", "gate"}) {
                var hand = at(name);
                var key = hand.getAsJsonObject("key");
                int joints = 0, controls = 0;
                for (var row : hand.getAsJsonArray("pattern")) {
                    for (char c : row.getAsString().toCharArray()) {
                        String part = FittedRecipes.id(key.get(String.valueOf(c)));
                        if (part.equals(fitting)) joints++;
                        if (part.equals("minecraft:lever")) controls++;
                    }
                }
                assertEquals(2, joints, name);
                assertEquals(1, controls, name);
            }
        }
    }

    @Test void aReducedPackCanRivetTheMeshWhenTheScrewSupplierIsAbsent() {
        add("test:mesh", """
                {"type":"minecraft:crafting_shaped","pattern":["pip","pip"],
                 "key":{"p":{"tag":"c:plates/iron"},"i":{"item":"minecraft:string"}},
                 "result":{"id":"createdeco:iron_mesh_fence","count":16}}
                """);
        ConstructionRecipes.apply(recipes, s -> s, s -> !s.equals("satiscraftory:screws"), false);
        assertEquals(1, recipes.size());
        var mesh = at("test:mesh");
        assertEquals(2, slots(mesh, "minecraft:iron_nugget"));
        assertFalse(mesh.getAsJsonObject("key").toString().contains("screws"));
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
