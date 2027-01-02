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
        assertTrue(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep).orElseThrow(), CROPS, ANIMALS));
        assertFalse(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep.named("Other")).orElseThrow(), CROPS, ANIMALS));
        assertFalse(line.matches(BioticLine.imprint(CROPS, wheat, ANIMALS, sheep.with("fleece", AllelePair.twice("clasp"))).orElseThrow(), CROPS, ANIMALS));
        assertTrue(BioticLine.imprint(CROPS, CROPS.wild("minecraft:carrots"), ANIMALS, sheep).isEmpty());
    }

    @Test void legacyMissingTissueMatchesExplicitWildInBothDirections() {
        var legacyWheat = new Genome(WHEAT, Map.of()).named("Heritage");
        var legacySheep = new Genome(SHEEP, Map.of()).named("Heritage");
        var wildWheat = legacyWheat.with("rib", AllelePair.twice("stiff"));
        var wildSheep = legacySheep.with("fleece", AllelePair.twice("slip"));
        assertTrue(BioticLine.sameSource(legacyWheat, wildWheat, CROPS, "rib"));
        assertTrue(BioticLine.sameSource(wildWheat, legacyWheat, CROPS, "rib"));
        assertTrue(BioticLine.sameSource(legacySheep, wildSheep, ANIMALS, "fleece"));
        assertTrue(BioticLine.sameSource(wildSheep, legacySheep, ANIMALS, "fleece"));
        var legacy = BioticLine.imprint(CROPS, legacyWheat, ANIMALS, legacySheep).orElseThrow();
        var wild = BioticLine.imprint(CROPS, wildWheat, ANIMALS, wildSheep).orElseThrow();
        assertTrue(legacy.matches(wild, CROPS, ANIMALS));
        assertTrue(wild.matches(legacy, CROPS, ANIMALS));

        assertFalse(BioticLine.sameSource(legacyWheat, wildWheat.named("Other"), CROPS, "rib"));
        assertFalse(BioticLine.sameSource(legacyWheat, new Genome("minecraft:carrots", Map.of()).named("Heritage"), CROPS, "rib"));
        assertFalse(BioticLine.sameSource(legacyWheat, wildWheat.with("rib", AllelePair.twice("spring")), CROPS, "rib"));
        assertFalse(BioticLine.sameSource(legacySheep, wildSheep.with("fleece", AllelePair.twice("clasp")), ANIMALS, "fleece"));
        var unknown = wildWheat.with("rib", AllelePair.twice("unknown"));
        assertFalse(BioticLine.sameSource(legacyWheat, unknown, CROPS, "rib"));
        assertTrue(BioticLine.sameSource(unknown, unknown, CROPS, "rib"));
        assertFalse(BioticLine.sameSource(legacyWheat, legacyWheat, ANIMALS, "rib"));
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
