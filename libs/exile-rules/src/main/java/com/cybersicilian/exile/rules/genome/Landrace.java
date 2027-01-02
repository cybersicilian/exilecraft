package com.cybersicilian.exile.rules.genome;

import java.util.HashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Where alleles come from (#54): seed with no recorded genes (bought, found, dropped by grass, planted by a villager)
 * is a landrace of the place it grows, rolled once from that place's allele weights. Cold places carry frost hardiness,
 * dry places drought hardiness, so a breeder's first variety is found by travelling, not crafted.
 */
public final class Landrace {
    private Landrace() {}

    /**
     * Rolls a genome: each of a gene's two alleles independently, by {@code weights} (gene id to allele id to weight).
     * A gene with no weights, or whose weights name no allele it has, is two wild alleles. Unknown allele ids are
     * skipped, so a stale data file can't make a gene the set doesn't define.
     */
    public static Genome roll(GeneSet set, String species, Map<String, Map<String, Double>> weights, RandomGenerator random) {
        Map<String, AllelePair> m = new HashMap<>();
        for (Gene g : set.genesFor(species)) {
            Map<String, Double> w = weights.getOrDefault(g.id(), Map.of());
            m.put(g.id(), AllelePair.of(pick(g, w, random), pick(g, w, random)));
        }
        return new Genome(species, m);
    }

    static String pick(Gene gene, Map<String, Double> weights, RandomGenerator random) {
        double total = 0;
        for (Allele a : gene.alleles()) total += Math.max(0, weights.getOrDefault(a.id(), 0.0));
        if (total <= 0) return gene.wild().id();
        double r = random.nextDouble() * total;
        for (Allele a : gene.alleles()) {
            double w = Math.max(0, weights.getOrDefault(a.id(), 0.0));
            if (r < w) return a.id();
            r -= w;
        }
        return gene.wild().id();
    }
}
