package com.cybersicilian.exile_core.world.decor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DecorPaletteTest {
    private static final DecorPalette P = DecorPalette.parse(JsonParser.parseString("""
            {"vars": {"wood": "spruce"},
             "roles": {"chair": ["a:{wood}_chair", {"block": "b:{wood}_chair", "weight": 3, "state": {"half": "lower"}},
                                 {"block": "minecraft:{wood}_stairs", "fallback": true}]}}""").getAsJsonObject());

    @Test
    void fillsVarsAndOverridesWin() {
        assertEquals("a:spruce_chair", P.fill("a:{wood}_chair", Map.of()));
        assertEquals("a:birch_chair", P.fill("a:{wood}_chair", Map.of("wood", "birch")));
    }

    @Test
    void picksByWeightAmongInstalled() {
        Set<String> all = Set.of("a:spruce_chair", "b:spruce_chair", "minecraft:spruce_stairs");
        assertEquals("a:spruce_chair", P.pick("chair", Map.of(), all::contains, n -> 0).block());
        DecorPalette.Choice b = P.pick("chair", Map.of(), all::contains, n -> 1);
        assertEquals("b:spruce_chair", b.block());
        assertEquals(Map.of("half", "lower"), b.state());
        assertEquals("b:spruce_chair", P.pick("chair", Map.of(), all::contains, n -> 3).block());
    }

    @Test
    void fallsBackWhenNothingElseIsInstalled() {
        assertEquals("minecraft:oak_stairs", P.pick("chair", Map.of("wood", "oak"), id -> id.startsWith("minecraft:"), n -> 0).block());
        assertNull(P.pick("lamp", Map.of(), id -> true, n -> 0));
        assertNull(P.pick("chair", Map.of(), id -> false, n -> 0));
    }
}
