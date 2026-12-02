package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SystemaTest {
    static final String GENERA = """
            {
              "Necrosus": ["Necrota", "Revenantia", "Ambulatores", "Necrosidae"],
              "Ossarius": ["Necrota", "Revenantia", "Ambulatores", "Ossariidae"]
            }
            """;
    static final Map<String, String> SPECIES = Map.of(
            "minecraft", """
                    {"zombie": "Necrosus vulgaris", "husk": "Necrosus vulgaris arenarius", "skeleton": "Ossarius sagittarius"}
                    """,
            "variantsandventures", """
                    {"gelid": "Necrosus vulgaris glacialis"}
                    """);

    @Test
    void readsBinomialsAndTrinomials() {
        assertEquals(new Taxon("Necrosus", "vulgaris", ""), Taxon.parse("Necrosus vulgaris").orElseThrow());
        Taxon gelid = Taxon.parse("Necrosus vulgaris glacialis").orElseThrow();
        assertEquals("glacialis", gelid.subspecies());
        assertEquals("Necrosus vulgaris", gelid.binomial());
        assertEquals("Necrosus vulgaris glacialis", gelid.toString());
        for (String bad : List.of("necrosus vulgaris", "Necrosus Vulgaris", "Necrosus", "Necrosus vulgaris a b", "Necro-sus vulgaris", ""))
            assertTrue(Taxon.parse(bad).isEmpty(), bad);
    }

    @Test
    void aGildedCritterIsTheVarietyAurumOfItsTaxon() {
        assertEquals("Apis mellifera var. aurum", Taxon.parse("Apis mellifera").orElseThrow().variety(Taxon.GILDED));
        assertEquals("Necrosus vulgaris glacialis var. aurum",
                Taxon.parse("Necrosus vulgaris glacialis").orElseThrow().variety(Taxon.GILDED));
    }

    @Test
    void aSoundTableHasNoProblemsAndNamesEveryEntityInIt() {
        Systema s = Systema.parse(GENERA, SPECIES);
        assertEquals(List.of(), s.problems());
        assertEquals("Necrosus vulgaris glacialis", s.taxon("variantsandventures:gelid").orElseThrow().toString());
        assertEquals(List.of("Necrota", "Revenantia", "Ambulatores", "Necrosidae", "Necrosus", "Necrosus vulgaris"),
                s.lineage("minecraft:zombie"));
        assertEquals(List.of("minecraft:zombie", "variantsandventures:gelid"), s.kin("minecraft:husk"));
        assertEquals(List.of(), s.kin("minecraft:skeleton"));
        assertEquals(List.of("minecraft:creeper"), s.unnamed(List.of("minecraft:zombie", "minecraft:creeper")));
    }

    @Test
    void aFormCountsForThePageOfItsSpecies() {
        Systema s = new Systema(Map.of(), Map.of("minecraft:wolf", "Canis lupus", "ars:summon_wolf", "Canis lupus",
                "a:elephant", "Loxodonta africana", "b:elephant", "Loxodonta africana", "c:elephant", "Loxodonta africana",
                "a:peddler", "Homo sapiens", "a:wayfarer", "Homo sapiens", "b:priest", "Homo sapiens"));
        List<String> pages = List.of("minecraft:wolf", "b:elephant", "a:elephant", "a:peddler", "a:wayfarer");
        assertEquals("minecraft:wolf", s.page("ars:summon_wolf", pages).orElseThrow());
        assertEquals("b:elephant", s.page("b:elephant", pages).orElseThrow());
        assertEquals("a:elephant", s.page("c:elephant", pages).orElseThrow());
        assertTrue(s.page("b:priest", pages).isEmpty(), "one stranger is not another");
        assertTrue(s.page("d:unnamed", pages).isEmpty());
    }

    @Test
    void findsMalformedNamesUnknownGeneraAndATangledTree() {
        Systema s = Systema.parse("""
                {
                  "Necrosus": ["Necrota", "Revenantia", "Ambulatores", "Necrosidae"],
                  "Ossarius": ["Necrota", "Mortuaria", "Ambulatores", "Ossariidae"],
                  "Ambulatores": ["Necrota", "Revenantia", "Ambulatores", "Necrosidae"],
                  "Short": ["Necrota"]
                }
                """, Map.of("minecraft", """
                {"zombie": "necrosus vulgaris", "creeper": "Herbacreeper explodens"}
                """));
        List<String> p = s.problems();
        assertTrue(p.stream().anyMatch(x -> x.contains("Ambulatores sits under both")), p.toString());
        assertTrue(p.stream().anyMatch(x -> x.contains("Ambulatores is both")), p.toString());
        assertTrue(p.stream().anyMatch(x -> x.contains("lists 1 ranks")), p.toString());
        assertTrue(p.stream().anyMatch(x -> x.contains("minecraft:zombie: 'necrosus vulgaris'")), p.toString());
        assertTrue(p.stream().anyMatch(x -> x.contains("genus Herbacreeper is not in genera.json")), p.toString());
    }

    @Test
    void pagesRevealTheTaxonWithTheHabitatEvenWhenTheirStagesPredateIt() {
        BestiaryEntry ring = BestiaryEntry.parse(BestiaryEntryTest.RING);
        assertEquals(List.of(), ring.problems());
        assertTrue(ring.stages().get(1).reveals().contains(BestiaryEntry.Field.TAXON));
        assertTrue(ring.revealed(2, 0, false).contains(BestiaryEntry.Field.TAXON));
        assertFalse(ring.revealed(1, 0, false).contains(BestiaryEntry.Field.TAXON));
        BestiaryEntry plain = BestiaryEntry.parse("""
                {"entity": "minecraft:zombie", "habitat": "minecraft:overworld"}
                """);
        assertTrue(plain.stages().get(1).reveals().contains(BestiaryEntry.Field.TAXON));
    }
}
