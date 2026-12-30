package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MaterialFittingsTest {
    private static Map<String, JsonElement> fit(String type, String output, int life) {
        var recipes = new HashMap<String, JsonElement>();
        recipes.put("other:alternate", JsonParser.parseString("""
                {"type":"%s","group":"test","pattern":["A A","AAA","AAA"],
                 "key":{"A":{"item":"other:stock"}},
                 "result":{"id":"%s","components":{"minecraft:repair_cost":2}}}
                """.formatted(type, output)));
        MaterialFittings.apply(recipes, x -> x, x -> life);
        return recipes;
    }

    @Test void sameMaterialOnBothRoutes() {
        for (String type : new String[]{"minecraft:crafting_shaped", "create:mechanical_crafting"}) {
            var recipes = fit(type, "exile_core:lockpick", 24);
            assertEquals(8, recipes.size());
            for (var entry : recipes.entrySet()) {
                JsonObject r = entry.getValue().getAsJsonObject();
                JsonObject c = r.getAsJsonObject("result").getAsJsonObject("components");
                String metal = c.getAsJsonObject("minecraft:custom_data").get("exile_spring").getAsString();
                assertEquals("c:springs/" + metal, r.getAsJsonObject("key").getAsJsonObject("F").get("tag").getAsString());
                assertEquals(2, c.get("minecraft:repair_cost").getAsInt());
                assertEquals("AFA", r.getAsJsonArray("pattern").get(0).getAsString());
                assertEquals(metal.equals("iron"), entry.getKey().equals("other:alternate"));
                int life = c.get("minecraft:max_damage").getAsInt();
                if (metal.equals("copper")) assertEquals(22, life);
                if (metal.equals("steel")) assertEquals(29, life);
            }
        }
    }

    @Test void armorVariantsAndFixedStocks() {
        assertEquals(14, fit("minecraft:crafting_shaped", "iceandfire:tide_deepblue_helmet", 100).size());
        assertEquals(14, fit("minecraft:crafting_shaped", "iceandfire:dragonsteel_ice_leggings", 100).size());
        var fixed = fit("minecraft:crafting_shaped", "immersiveengineering:connector_mv_relay", 0);
        assertEquals(1, fixed.size());
        assertTrue(fixed.toString().contains("c:wires/electrum"));
        assertFalse(fixed.toString().contains("max_damage"));
        assertFalse(fit("minecraft:crafting_shaped", "other:iron_helmet", 100).toString().contains("foils"));
    }

    @Test void casingSwapsKeepTheMechanism() {
        var recipes = new HashMap<String, JsonElement>();
        recipes.put("mod:raw", JsonParser.parseString("""
                {"type":"minecraft:crafting_shapeless","ingredients":[{"item":"create:shaft"}],
                 "result":{"id":"create:clutch"}}
                """));
        recipes.put("mod:swap", JsonParser.parseString("""
                {"type":"minecraft:crafting_shapeless","ingredients":[{"tag":"create:clutches"},{"tag":"c:plates/iron"}],
                 "result":{"id":"create:clutch"}}
                """));
        MaterialFittings.apply(recipes, x -> x, x -> 0);
        assertTrue(recipes.get("mod:raw").toString().contains("c:springs/iron"));
        assertFalse(recipes.get("mod:swap").toString().contains("springs"));
    }

    @Test void tradeoffsHaveOppositeCostsAndSafeDefaults() {
        var steel = FittingMetal.resolve("spring", "steel");
        var copper = FittingMetal.resolve("spring", "copper");
        assertTrue(steel.impact() < copper.impact());
        assertTrue(steel.pinRoll(.1) < .1 && copper.pinRoll(.1) > .1);
        assertTrue(steel.bow() > copper.bow());
        var silver = FittingMetal.resolve("foil", "silver");
        assertTrue(silver.conductivity() > 0 && silver.heat() < 0);
        assertEquals(2.6, silver.attraction(2), 1e-6);
        assertEquals(1, silver.attraction(1));
        assertEquals(0, FittingMetal.resolve("spring", "lead").rebound());
        assertEquals(0, FittingMetal.resolve("wire", "missing").conductivity());
        for (var m : FittingMetal.options("foil")) {
            assertTrue(Math.abs(m.conductivity()) * 3 <= 24);
            assertTrue(Math.abs(m.heat()) * 3 <= 21);
        }
    }

    @Test void previewsShowOnlyApplicableEffects() {
        for (String type : new String[]{"minecraft:crafting_shaped", "create:mechanical_crafting"}) {
            var boots = fit(type, "iceandfire:dragonsteel_ice_boots", 100).toString();
            assertTrue(boots.contains("fitting.fall"));
            assertFalse(boots.contains("fitting.fire"));
            var chest = fit(type, "iceandfire:armor_red_chestplate", 100).toString();
            assertTrue(chest.contains("fitting.shock") && chest.contains("fitting.fire"));
            assertTrue(fit(type, "exile_core:cloud_fly", 32).toString().contains("fitting.draw"));
        }
    }
}
