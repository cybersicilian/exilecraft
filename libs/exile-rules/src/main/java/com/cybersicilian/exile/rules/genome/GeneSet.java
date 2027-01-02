package com.cybersicilian.exile.rules.genome;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The genes one kind of organism carries (#54): crops, later bees, trees and livestock, each one set, so there is one
 * genetics to learn. {@code vigor} is hybrid vigor: at full heterozygosity (every gene's two alleles differ) each
 * listed stat is multiplied by {@code 1 + vigor}, scaling down linearly as genes breed true. A cross of two true-bred
 * lines that differ everywhere is fully vigorous; saving its seed loses about half the vigor each generation.
 */
public record GeneSet(String kind, List<Gene> genes, Map<String, Double> vigor) {
    public GeneSet {
        if (kind == null || kind.isBlank()) throw new IllegalArgumentException("kind is blank");
        genes = List.copyOf(genes);
        vigor = Map.copyOf(vigor);
        Set<String> seen = new HashSet<>();
        for (Gene g : genes) if (!seen.add(g.id())) throw new IllegalArgumentException(kind + ": gene " + g.id() + " listed twice");
        for (Map.Entry<String, Double> e : vigor.entrySet())
            if (!Double.isFinite(e.getValue()) || e.getValue() < 0) throw new IllegalArgumentException(kind + ": vigor " + e.getKey() + " must be >= 0");
    }

    /** Species-specific genes do not dilute vigor or introduce extra rolls in other organisms. */
    public List<Gene> genesFor(String species) {
        return genes.stream().filter(g -> g.appliesTo(species)).toList();
    }

    public Optional<Gene> gene(String id) {
        for (Gene g : genes) if (g.id().equals(id)) return Optional.of(g);
        return Optional.empty();
    }

    /** A wild organism of {@code species}: two copies of each gene's wild type. */
    public Genome wild(String species) {
        Map<String, AllelePair> m = new HashMap<>();
        for (Gene g : genesFor(species)) m.put(g.id(), AllelePair.twice(g.wild().id()));
        return new Genome(species, m);
    }

    /** The organism's pair for {@code gene}; a gene it has no record of is two wild alleles. */
    public AllelePair pair(Genome genome, Gene gene) {
        AllelePair p = genome.genes().get(gene.id());
        return p != null ? p : AllelePair.twice(gene.wild().id());
    }

    public Allele showing(Genome genome, Gene gene) {
        return gene.showing(pair(genome, gene));
    }

    /** The share of genes whose two alleles differ, 0 (true-bred everywhere) to 1. */
    public double heterozygosity(Genome genome) {
        List<Gene> active = genesFor(genome.species());
        if (active.isEmpty()) return 0;
        int mixed = 0;
        for (Gene g : active) if (!pair(genome, g).homozygous()) mixed++;
        return (double) mixed / active.size();
    }

    /** True-bred: every gene's two alleles match, so the organism's offspring by itself are its exact copies. */
    public boolean trueBred(Genome genome) {
        return heterozygosity(genome) == 0;
    }

    /** The product of the showing alleles' multipliers on {@code stat}, times hybrid vigor. 1 for a wild organism. */
    public double stat(Genome genome, String stat) {
        double v = 1;
        for (Gene g : genesFor(genome.species())) v *= showing(genome, g).stat(stat);
        return v * (1 + vigor.getOrDefault(stat, 0.0) * heterozygosity(genome));
    }

    /** Whether a showing allele gives the organism {@code trait}. */
    public boolean has(Genome genome, String trait) {
        for (Gene g : genesFor(genome.species())) if (showing(genome, g).traits().contains(trait)) return true;
        return false;
    }

    /** Drops genes this set doesn't have (an allele the set renamed reads as wild through {@link Gene#alleleOrWild}). */
    public Genome clean(Genome genome) {
        Map<String, AllelePair> m = new HashMap<>();
        for (Gene g : genesFor(genome.species())) m.put(g.id(), pair(genome, g));
        return new Genome(genome.species(), m, genome.line(), genome.locked().filter(l -> m.containsKey(l)));
    }
}
