package com.cybersicilian.exile.rules.genome;

import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BioticLineTest {
    private static final String WHEAT = "minecraft:wheat", SHEEP = "minecraft:sheep";
    private static final Gene RIB = new Gene("rib", List.of(Allele.plain("stiff", 0), Allele.plain("spring", 1)), List.of(WHEAT));
    private static final Gene FLEECE = new Gene("fleece", List.of(Allele.plain("slip", 0), Allele.plain("clasp", 1)), List.of(SHEEP));
    private static final GeneSet CROPS = new GeneSet("crop", List.of(GenomeTest.YIELD, RIB), Map.of("yield", 0.4));
    private static final GeneSet ANIMALS = new GeneSet("livestock", List.of(FLEECE), Map.of());

    @Test void crossAndPredictBothTissues() {
        var random = new Random(3878);
        var wheat = Breeding.offspring(CROPS, CROPS.wild(WHEAT), CROPS.wild(WHEAT).with("rib", AllelePair.twice("spring")), random);
        var sheep = Breeding.offspring(ANIMALS, ANIMALS.wild(SHEEP), ANIMALS.wild(SHEEP).with("fleece", AllelePair.twice("clasp")), random);
        assertEquals(0.75, Breeding.chanceShowing(CROPS, wheat, wheat, RIB, "spring"));
        assertEquals(0.75, Breeding.chanceShowing(ANIMALS, sheep, sheep, FLEECE, "clasp"));
        assertEquals(0.25, Breeding.geneOdds(ANIMALS, sheep, sheep, FLEECE).get(AllelePair.twice("clasp")));
        var line = BioticLine.imprint(CROPS, wheat, ANIMALS, sheep).orElseThrow();
        assertEquals(BioticLine.Rib.SPRING, line.rib());
        assertEquals(BioticLine.Fleece.CLASP, line.fleece());
        assertTrue(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep).orElseThrow()));
        assertFalse(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep.named("Other")).orElseThrow()));
        assertFalse(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep.with("fleece", AllelePair.twice("clasp"))).orElseThrow()));
        assertTrue(BioticLine.imprint(CROPS, CROPS.wild("minecraft:carrots"), ANIMALS, sheep).isEmpty());
    }

    @Test void unrelatedSpeciesKeepTheirExistingRollsAndVigor() {
        var carrot = CROPS.wild("minecraft:carrots").with("yield", AllelePair.of("fair", "meagre"));
        assertEquals(1.0, CROPS.heterozygosity(carrot));
        assertEquals(1, BreedingSheet.of(CROPS, carrot, carrot).rows().size());
        assertEquals(carrot, CROPS.clean(carrot.with("rib", AllelePair.twice("spring"))));
        var cow = Landrace.roll(ANIMALS, "minecraft:cow", Map.of("fleece", Map.of("clasp", 1.0)), new Random(4));
        assertTrue(cow.genes().isEmpty());
        assertTrue(CROPS.trueBred(new Genome(WHEAT, Map.of())));
    }
}
