package com.cybersicilian.exile_core.crafting.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LargeGridRecipesTest {
    private static JsonObject grid(String... rows) {
        var recipe = JsonParser.parseString("""
                {"type":"exile_core:shaped","pattern":[],"key":{"X":{"tag":"c:plates/steel"}},
                 "result":{"id":"test:frame","count":12},"neoforge:conditions":[{"type":"test:installed"}]}
                """).getAsJsonObject();
        for (String row : rows) recipe.getAsJsonArray("pattern").add(row);
        return recipe;
    }

    @Test
    void preservesEveryExpandedShapeAndItsBatch() {
        for (int w = 1; w <= 7; w++) for (int h = 1; h <= 7; h++) {
            var rows = new String[h];
            java.util.Arrays.fill(rows, "X".repeat(w));
            if (h > 2 && w > 2) rows[1] = "X" + " ".repeat(w - 2) + "X";
            Map<String, JsonElement> recipes = new HashMap<>();
            var hand = grid(rows);
            recipes.put("test:parts/frame", hand);
            LargeGridRecipes.apply(recipes, s -> s, id -> false);
            int ring = Math.max(w, h);
            if (ring <= 3 || ring > 6) {
                assertEquals(1, recipes.size());
                continue;
            }
            var drive = recipes.get("exile_core:mechanical/test/parts/frame").getAsJsonObject();
            assertEquals("create:mechanical_crafting", drive.get("type").getAsString());
            assertTrue(drive.get("accept_mirrored").getAsBoolean());
            for (var field : new String[]{"key", "pattern", "result", "neoforge:conditions"})
                assertEquals(hand.get(field), drive.get(field));
            assertEquals(grid(rows), hand);
            assertNotSame(hand.get("key"), drive.get("key"));
        }
    }

    @Test
    void respectsAuthoredRecipesAndCuts() {
        Map<String, JsonElement> recipes = new HashMap<>();
        var authored = FittedRecipes.mechanical(grid("XXXX"));
        recipes.put("exile_core:gadget/reel", grid("XXXX"));
        recipes.put("exile_core:mechanical/gadget/reel", authored);
        recipes.put("test:removed", grid("XXXX"));
        var custom = grid("XXXX");
        custom.addProperty("type", "exile_core:shaped_colour");
        recipes.put("test:colour", custom);
        LargeGridRecipes.apply(recipes, s -> s, "exile_core:mechanical/test/removed"::equals);
        assertEquals(4, recipes.size());
        assertSame(authored, recipes.get("exile_core:mechanical/gadget/reel"));
        for (String id : new String[]{"ae2:network/blocks/quantum_link", "exile_core:duratium_machine_frame",
                "exile_core:gadget/reel", "exile_core:trinket/mask"})
            assertEquals(id, LargeGridRecipes.handId(LargeGridRecipes.poweredId(id)));
        assertEquals("create:mechanical_crafting/crushing_wheel",
                LargeGridRecipes.handId("create:mechanical_crafting/crushing_wheel"));
    }
}
