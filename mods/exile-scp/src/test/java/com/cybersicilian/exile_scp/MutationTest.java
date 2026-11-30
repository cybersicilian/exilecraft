package com.cybersicilian.exile_scp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_scp.mutation.Mutation;
import com.cybersicilian.exile_scp.mutation.MutationPicker;
import com.cybersicilian.exile_scp.mutation.MutationRule;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MutationTest {
    private static Mutation parse(String id, String json) {
        return Mutation.parse(id, JsonParser.parseString(json).getAsJsonObject());
    }

    private static final Mutation FUNGAL = parse("exile_scp:fungal",
            "{\"epithet\":\"fungicola\",\"rules\":[\"slows_nearby\",\"fire_weak\"],\"biomes\":[\"minecraft:lush_caves\",\"#c:is_mushroom\"],\"extra_loot\":\"exile_scp:mutations/fungal\"}");
    private static final Mutation TAINTED = parse("exile_scp:tainted",
            "{\"epithet\":\"infectus\",\"rules\":[\"poisons_on_hit\",\"fire_immune\"],\"structures\":[\"exile_frontier:sunken_foundry\"],\"ground\":[\"#exile_scp:tainted_ground\"],\"specimens\":[\"exile_scp:carbuncle\"]}");

    @Test
    void parsesRulesPlacesAndLoot() {
        assertEquals("fungicola", FUNGAL.epithet());
        assertEquals(Set.of(MutationRule.SLOWS_NEARBY, MutationRule.FIRE_WEAK), FUNGAL.rules());
        assertTrue(FUNGAL.has(MutationRule.FIRE_WEAK));
        assertFalse(FUNGAL.has(MutationRule.FIRE_IMMUNE));
        assertEquals("exile_scp:mutations/fungal", FUNGAL.extraLoot());
        assertEquals("fungal", FUNGAL.path());
        assertEquals(1, FUNGAL.weight());
        assertTrue(FUNGAL.fits("exile_scp:anything"), "no specimen list means any specimen");
        assertFalse(TAINTED.fits("exile_scp:pest"));
    }

    @Test
    void refusesUnknownRulesAndMissingEpithets() {
        assertThrows(IllegalArgumentException.class, () -> parse("x:y", "{\"epithet\":\"a\",\"rules\":[\"glows\"]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("x:y", "{\"rules\":[\"fire_weak\"]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("x:y", "{\"epithet\":\"a\",\"weight\":0}"));
    }

    @Test
    void everyRuleHasALowerCaseId() {
        for (MutationRule r : MutationRule.values()) assertEquals(r, MutationRule.byId(r.id()).orElseThrow());
    }

    @Test
    void picksByBiomeTagStructureAndSpecimen() {
        List<Mutation> all = List.of(FUNGAL, TAINTED);
        assertEquals(FUNGAL, MutationPicker.pick(all, "exile_scp:carbuncle", "#c:is_mushroom"::equals, s -> false, 0.5));
        assertEquals(TAINTED, MutationPicker.pick(all, "exile_scp:carbuncle", b -> false,
                "exile_frontier:sunken_foundry"::equals, 0.5));
        assertNull(MutationPicker.pick(all, "exile_scp:pest", b -> false, "exile_frontier:sunken_foundry"::equals, 0.5),
                "the tainted form is the carbuncle's only");
        assertNull(MutationPicker.pick(all, "exile_scp:carbuncle", "minecraft:plains"::equals, s -> false, 0.5));
    }

    @Test
    void picksByTheGroundItStandsOnOrGrips() {
        List<Mutation> all = List.of(FUNGAL, TAINTED);
        assertEquals(List.of("#exile_scp:tainted_ground"), TAINTED.ground());
        assertEquals(TAINTED, MutationPicker.pick(all, "exile_scp:carbuncle", b -> false, s -> false,
                "#exile_scp:tainted_ground"::equals, 0.5));
        assertNull(MutationPicker.pick(all, "exile_scp:carbuncle", b -> false, s -> false, "#minecraft:dirt"::equals, 0.5));
        assertTrue(FUNGAL.ground().isEmpty(), "no ground list means the ground never picks it");
    }

    @Test
    void weightSharesOutSeveralMatches() {
        JsonObject heavy = JsonParser.parseString("{\"epithet\":\"b\",\"biomes\":\"minecraft:lush_caves\",\"weight\":3}").getAsJsonObject();
        Mutation b = Mutation.parse("x:b", heavy);
        List<Mutation> all = List.of(FUNGAL, b);
        assertEquals(FUNGAL, MutationPicker.pick(all, "s", "minecraft:lush_caves"::equals, s -> false, 0.1));
        assertEquals(b, MutationPicker.pick(all, "s", "minecraft:lush_caves"::equals, s -> false, 0.3));
        assertEquals(b, MutationPicker.pick(all, "s", "minecraft:lush_caves"::equals, s -> false, 1.0));
    }
}
