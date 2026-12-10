package com.cybersicilian.exile.rules.genome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class GenomeTest {
    // The crop set's shape: improved alleles dominant over the wild type, poor ones recessive.
    static final Gene YIELD = new Gene("yield", List.of(
            Allele.plain("fair", 1),
            new Allele("bountiful", 2, Map.of("yield", 1.5), Set.of()),
            new Allele("meagre", 0, Map.of("yield", 0.75), Set.of())));
    static final Gene GROWTH = new Gene("growth", List.of(
            Allele.plain("steady", 1),
            new Allele("brisk", 2, Map.of("growth", 1.5), Set.of())));
    static final Gene HARDINESS = new Gene("hardiness", List.of(
            Allele.plain("tender", 1),
            new Allele("frost_hardy", 2, Map.of(), Set.of("frost_hardy")),
            new Allele("drought_hardy", 2, Map.of(), Set.of("drought_hardy"))));
    static final GeneSet CROPS = new GeneSet("crop", List.of(YIELD, GROWTH, HARDINESS), Map.of("yield", 0.4));

    static Genome line(String yield, String growth, String hardiness) {
        return new Genome("minecraft:wheat", Map.of(
                "yield", AllelePair.twice(yield), "growth", AllelePair.twice(growth), "hardiness", AllelePair.twice(hardiness)));
    }

    @Test
    void pairIsUnordered() {
        assertEquals(AllelePair.of("a", "b"), AllelePair.of("b", "a"));
        assertTrue(AllelePair.twice("a").homozygous());
        assertFalse(AllelePair.of("a", "b").homozygous());
    }

    @Test
    void dominanceThenListOrderDecidesWhatShows() {
        assertEquals("bountiful", YIELD.showing(AllelePair.of("fair", "bountiful")).id());
        assertEquals("fair", YIELD.showing(AllelePair.of("fair", "meagre")).id());
        assertEquals("meagre", YIELD.showing(AllelePair.twice("meagre")).id());
        assertEquals("frost_hardy", HARDINESS.showing(AllelePair.of("drought_hardy", "frost_hardy")).id());
        assertEquals("meagre", YIELD.carried(AllelePair.of("fair", "meagre")).id());
    }

    @Test
    void unknownAllelesAndMissingGenesReadWild() {
        Genome g = new Genome("minecraft:wheat", Map.of("yield", AllelePair.twice("gone")));
        assertEquals("fair", CROPS.showing(g, YIELD).id());
        assertEquals("steady", CROPS.showing(g, GROWTH).id());
        assertEquals(1.0, CROPS.stat(CROPS.wild("x"), "yield"), 1e-9);
    }

    @Test
    void punnettOfTwoCarriersIsOneTwoOne() {
        Map<AllelePair, Double> sq = Breeding.punnett(AllelePair.of("fair", "meagre"), AllelePair.of("fair", "meagre"));
        assertEquals(0.25, sq.get(AllelePair.twice("fair")), 1e-9);
        assertEquals(0.5, sq.get(AllelePair.of("fair", "meagre")), 1e-9);
        assertEquals(0.25, sq.get(AllelePair.twice("meagre")), 1e-9);
        Genome carrier = line("fair", "steady", "tender").with("yield", AllelePair.of("fair", "meagre"));
        assertEquals(0.25, Breeding.chanceShowing(CROPS, carrier, carrier, YIELD, "meagre"), 1e-9);
    }

    @Test
    void trueBredSelfsToExactCopies() {
        Genome a = line("bountiful", "brisk", "frost_hardy").named("Gold");
        SplittableRandom r = new SplittableRandom(1);
        for (int i = 0; i < 50; i++) assertEquals(a, Breeding.offspring(CROPS, a, a, r));
        assertTrue(CROPS.trueBred(a));
    }

    @Test
    void hybridOfTwoTrueLinesIsUniformVigorousAndShowsBoth() {
        Genome yieldLine = line("bountiful", "steady", "tender");
        Genome growthLine = line("fair", "brisk", "frost_hardy");
        SplittableRandom r = new SplittableRandom(7);
        Genome f1 = Breeding.offspring(CROPS, yieldLine, growthLine, r);
        for (int i = 0; i < 20; i++) assertEquals(f1, Breeding.offspring(CROPS, yieldLine, growthLine, r));
        assertEquals(1.0, CROPS.heterozygosity(f1), 1e-9);
        assertEquals(1.5 * 1.4, CROPS.stat(f1, "yield"), 1e-9);
        assertEquals(1.5, CROPS.stat(f1, "growth"), 1e-9);
        assertTrue(CROPS.has(f1, "frost_hardy"));
        assertEquals(1.5, CROPS.stat(yieldLine, "yield"), 1e-9);
    }

    @Test
    void savedHybridSeedLosesVigorOnAverage() {
        Genome f1 = Breeding.offspring(CROPS, line("bountiful", "steady", "tender"), line("fair", "brisk", "frost_hardy"), new SplittableRandom(3));
        SplittableRandom r = new SplittableRandom(11);
        double sum = 0;
        int n = 20_000;
        for (int i = 0; i < n; i++) sum += CROPS.heterozygosity(Breeding.offspring(CROPS, f1, f1, r));
        assertEquals(0.5, sum / n, 0.02);
    }

    @Test
    void lineNamePassesOnlyWithinTheLine() {
        Genome a = line("bountiful", "steady", "tender").named("Gold");
        Genome b = line("fair", "brisk", "tender").named("Swift");
        SplittableRandom r = new SplittableRandom(5);
        assertEquals(Optional.of("Gold"), Breeding.offspring(CROPS, a, a, r).line());
        assertEquals(Optional.empty(), Breeding.offspring(CROPS, a, b, r).line());
        assertEquals(Optional.empty(), Breeding.offspring(CROPS, a, a.unnamed(), r).line());
    }

    @Test
    void landraceFollowsWeightsAndIgnoresUnknownAlleles() {
        Map<String, Map<String, Double>> cold = Map.of("hardiness", Map.of("frost_hardy", 1.0), "growth", Map.of("nope", 5.0));
        Genome g = Landrace.roll(CROPS, "minecraft:wheat", cold, new SplittableRandom(2));
        assertEquals(AllelePair.twice("frost_hardy"), g.genes().get("hardiness"));
        assertEquals(AllelePair.twice("steady"), g.genes().get("growth"));
        assertEquals(AllelePair.twice("fair"), g.genes().get("yield"));
    }

    @Test
    void mutationLuckHasAFloor() {
        assertEquals(0.1, MutationLuck.chance(0.1, 0), 1e-9);
        assertEquals(0.3, MutationLuck.chance(0.1, 2), 1e-9);
        assertEquals(1.0, MutationLuck.chance(0.1, 9), 1e-9);
        assertEquals(10, MutationLuck.worstCase(0.1));
        assertEquals(1, MutationLuck.worstCase(1));
        assertThrows(IllegalArgumentException.class, () -> MutationLuck.chance(0, 1));
    }

    @Test
    void setsRejectDuplicates() {
        assertThrows(IllegalArgumentException.class, () -> new Gene("g", List.of(Allele.plain("a", 0), Allele.plain("a", 1))));
        assertThrows(IllegalArgumentException.class, () -> new GeneSet("k", List.of(YIELD, YIELD), Map.of()));
    }

    @Test
    void aLockedGenePassesOnUnchanged() {
        // #3037 Geneweaver: a hybrid locked on yield always gives its own yield pair, whatever the other parent.
        Genome locked = new Genome("minecraft:wheat", Map.of("yield", AllelePair.of("bountiful", "meagre"),
                "growth", AllelePair.of("brisk", "steady"))).lock("yield");
        Genome other = line("fair", "steady", "tender");
        SplittableRandom r = new SplittableRandom(7);
        for (int i = 0; i < 200; i++) {
            Genome kid = Breeding.offspring(CROPS, locked, other, r);
            assertEquals(AllelePair.of("bountiful", "meagre"), CROPS.pair(kid, YIELD));
            assertEquals(Optional.of("yield"), kid.locked());
            Genome back = Breeding.offspring(CROPS, other, locked, r);   // the father's lock holds too
            assertEquals(AllelePair.of("bountiful", "meagre"), CROPS.pair(back, YIELD));
        }
        assertEquals(Optional.empty(), locked.lock(null).locked());
        assertEquals(Optional.empty(), CROPS.clean(locked.lock("no_such_gene")).locked());
    }
}
