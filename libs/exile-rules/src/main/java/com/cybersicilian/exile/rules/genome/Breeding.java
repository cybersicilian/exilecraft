package com.cybersicilian.exile.rules.genome;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Mendel's rules for the one genome (#54). Each parent passes one of its two alleles for each gene, either with even
 * odds, independently per gene. Nothing is hidden beyond these odds: {@link #odds} is what the Ledger's Breeding page
 * draws as Punnett squares, and {@link #offspring} rolls exactly those odds.
 */
public final class Breeding {
    private Breeding() {}

    /** The four equally likely children of one gene (a Punnett square), merged: genotype to chance. */
    public static Map<AllelePair, Double> punnett(AllelePair mother, AllelePair father) {
        Map<AllelePair, Double> out = new LinkedHashMap<>();
        String[] m = {mother.first(), mother.second()};
        String[] f = {father.first(), father.second()};
        for (String a : m) for (String b : f) out.merge(AllelePair.of(a, b), 0.25, Double::sum);
        return out;
    }

    /** Every gene's Punnett square for a cross: gene id to (genotype to chance). */
    public static Map<String, Map<AllelePair, Double>> odds(GeneSet set, Genome mother, Genome father) {
        Map<String, Map<AllelePair, Double>> out = new LinkedHashMap<>();
        for (Gene g : set.genesFor(mother.species())) out.put(g.id(), geneOdds(set, mother, father, g));
        return out;
    }

    /** Offspring distribution for one gene, including the same lock precedence as offspring. */
    public static Map<AllelePair, Double> geneOdds(GeneSet set, Genome mother, Genome father, Gene gene) {
        Genome locker = mother.locked().isPresent() ? mother : father;
        if (locker.locked().filter(gene.id()::equals).isPresent()) return Map.of(set.pair(locker, gene), 1.0);
        return punnett(set.pair(mother, gene), set.pair(father, gene));
    }

    /** The chance the cross shows {@code allele} for {@code gene}. */
    public static double chanceShowing(GeneSet set, Genome mother, Genome father, Gene gene, String allele) {
        double p = 0;
        for (Map.Entry<AllelePair, Double> e : geneOdds(set, mother, father, gene).entrySet())
            if (gene.showing(e.getKey()).id().equals(allele)) p += e.getValue();
        return p;
    }

    /**
     * One child of the cross. It is the mother's species; a named line passes on only when both parents are of it
     * (a line crossed with an outsider is a new, unnamed line). Selfing is {@code offspring(set, g, g, r)}. A locked
     * gene (Geneweaver, #3037) passes on unchanged: the child takes the locking parent's pair for it, the mother's
     * lock first, and keeps the lock.
     */
    public static Genome offspring(GeneSet set, Genome mother, Genome father, RandomGenerator random) {
        Objects.requireNonNull(random, "random");
        Map<String, AllelePair> child = new HashMap<>();
        for (Gene g : set.genesFor(mother.species())) {
            AllelePair m = set.pair(mother, g);
            AllelePair f = set.pair(father, g);
            String fromMother = random.nextBoolean() ? m.first() : m.second();
            String fromFather = random.nextBoolean() ? f.first() : f.second();
            child.put(g.id(), AllelePair.of(fromMother, fromFather));
        }
        Genome locker = mother.locked().isPresent() ? mother : father;
        java.util.Optional<String> lock = locker.locked().filter(child::containsKey);
        for (Gene g : set.genesFor(mother.species())) if (lock.isPresent() && g.id().equals(lock.get())) child.put(g.id(), set.pair(locker, g));
        boolean sameLine = mother.line().isPresent() && mother.line().equals(father.line());
        return new Genome(mother.species(), child, sameLine ? mother.line() : java.util.Optional.empty(), lock);
    }
}
