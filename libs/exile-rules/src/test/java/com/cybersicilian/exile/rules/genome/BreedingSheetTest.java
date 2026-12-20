package com.cybersicilian.exile.rules.genome;

import static com.cybersicilian.exile.rules.genome.GenomeTest.CROPS;
import static com.cybersicilian.exile.rules.genome.GenomeTest.YIELD;
import static com.cybersicilian.exile.rules.genome.GenomeTest.line;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** The Breeding page's model (#1012): its numbers are {@link Breeding}'s, per gene and for the whole cross. */
class BreedingSheetTest {
    @Test
    void genotypesMatchBreedingOddsAndShowingMatchesChanceShowing() {
        Genome mother = line("fair", "brisk", "tender").with("yield", AllelePair.of("fair", "meagre"));
        Genome father = line("bountiful", "steady", "frost_hardy").with("yield", AllelePair.of("meagre", "bountiful"));
        BreedingSheet sheet = BreedingSheet.of(CROPS, mother, father);
        Map<String, Map<AllelePair, Double>> odds = Breeding.odds(CROPS, mother, father);
        assertEquals(CROPS.genes().size(), sheet.rows().size());
        for (BreedingSheet.Row row : sheet.rows()) {
            assertEquals(odds.get(row.gene().id()), row.genotypes(), row.gene().id());
            for (Allele a : row.gene().alleles())
                assertEquals(Breeding.chanceShowing(CROPS, mother, father, row.gene(), a.id()),
                        row.showing().getOrDefault(a.id(), 0.0), 1e-9, row.gene().id() + "/" + a.id());
            assertEquals(1.0, row.showing().values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
        }
        // yield: fair/meagre x bountiful/meagre: half bountiful, a quarter fair, a quarter meagre
        BreedingSheet.Row yield = sheet.rows().get(0);
        assertEquals(YIELD, yield.gene());
        assertEquals(0.5, yield.showing().get("bountiful"), 1e-9);
        assertEquals(0.25, yield.showing().get("fair"), 1e-9);
        assertEquals(0.25, yield.showing().get("meagre"), 1e-9);
    }

    @Test
    void twoTrueLinesThatDifferEverywhereGiveFullVigorAndNoTrueBredChild() {
        Genome a = line("bountiful", "brisk", "frost_hardy");
        Genome b = line("fair", "steady", "tender");
        BreedingSheet sheet = BreedingSheet.of(CROPS, a, b);
        assertEquals(1.0, sheet.vigorShare(), 1e-9);
        assertEquals(0.0, sheet.trueBredChance(), 1e-9);
        assertEquals(1.4, sheet.vigor(CROPS, "yield"), 1e-9);
        assertEquals(1.0, sheet.vigor(CROPS, "growth"), 1e-9);
    }

    @Test
    void selfingATrueLineBreedsTrue() {
        Genome a = line("bountiful", "brisk", "frost_hardy");
        BreedingSheet sheet = BreedingSheet.of(CROPS, a, a);
        assertEquals(0.0, sheet.vigorShare(), 1e-9);
        assertEquals(1.0, sheet.trueBredChance(), 1e-9);
        for (BreedingSheet.Row row : sheet.rows()) assertEquals(1, row.showing().size(), row.gene().id());
    }

    @Test
    void selfingAHybridHalvesItsVigor() {
        Genome f1 = new Genome("minecraft:wheat", Map.of(
                "yield", AllelePair.of("bountiful", "fair"), "growth", AllelePair.of("brisk", "steady"),
                "hardiness", AllelePair.of("frost_hardy", "tender")));
        BreedingSheet sheet = BreedingSheet.of(CROPS, f1, f1);
        assertEquals(0.5, sheet.vigorShare(), 1e-9);
        assertEquals(0.125, sheet.trueBredChance(), 1e-9);
        assertFalse(sheet.rows().get(0).showing().containsKey("meagre"));
    }

    @Test
    void lockedGenesPredictThePairActuallyInherited() {
        Genome mother = line("fair", "brisk", "tender")
                .with("yield", AllelePair.of("fair", "meagre")).lock("yield");
        Genome father = line("bountiful", "steady", "frost_hardy").lock("growth");
        for (Genome[] parents : new Genome[][] {{mother, father}, {father, mother}, {mother.lock(null), father}}) {
            BreedingSheet sheet = BreedingSheet.of(CROPS, parents[0], parents[1]);
            Map<String, Map<AllelePair, Double>> odds = Breeding.odds(CROPS, parents[0], parents[1]);
            for (BreedingSheet.Row row : sheet.rows()) assertEquals(odds.get(row.gene().id()), row.genotypes());
            var random = new java.util.Random(54);
            for (int i = 0; i < 100; i++) {
                Genome child = Breeding.offspring(CROPS, parents[0], parents[1], random);
                for (Gene gene : CROPS.genes())
                    assertTrue(odds.get(gene.id()).containsKey(CROPS.pair(child, gene)), gene.id());
            }
        }
        assertEquals(Map.of(AllelePair.of("fair", "meagre"), 1.0),
                BreedingSheet.of(CROPS, mother, father).rows().get(0).genotypes());
    }
}
