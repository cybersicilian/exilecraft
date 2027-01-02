package com.cybersicilian.exile.rules.genome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the Ledger's Breeding page shows for two parents before you plant (#1012): per gene, both parents' pairs, the
 * Punnett square ({@link Breeding#punnett}) and the chance each allele shows; for the cross as a whole, the children's
 * expected share of mixed genes (the hybrid vigor they can expect) and the chance a child breeds true. Pure and
 * side-free, so the page, the greenhouse's cross board or a tooltip can draw the same numbers.
 *
 * @param rows           one per gene of the set, in the set's order
 * @param vigorShare     the expected share of the children's genes whose two alleles differ, 0 to 1; a stat's
 *                       expected vigor multiplier is {@code 1 + set.vigor(stat) * vigorShare} ({@link #vigor})
 * @param trueBredChance the chance a child is true-bred everywhere (its own seed then breeds true)
 */
public record BreedingSheet(List<Row> rows, double vigorShare, double trueBredChance) {
    public BreedingSheet {
        rows = List.copyOf(rows);
    }

    /**
     * One gene of the cross.
     *
     * @param genotypes genotype to chance, as {@link Breeding#odds} gives it (sums to 1)
     * @param showing   allele id to the chance it shows, in the gene's allele order, only alleles that can show
     */
    public record Row(Gene gene, AllelePair mother, AllelePair father, Map<AllelePair, Double> genotypes, Map<String, Double> showing) {
        public Row {
            genotypes = Collections.unmodifiableMap(new LinkedHashMap<>(genotypes));
            showing = Collections.unmodifiableMap(new LinkedHashMap<>(showing));
        }

        /** The chance the child's two alleles for this gene differ. */
        public double mixedChance() {
            double p = 0;
            for (Map.Entry<AllelePair, Double> e : genotypes.entrySet()) if (!e.getKey().homozygous()) p += e.getValue();
            return p;
        }
    }

    /** The sheet for {@code mother} crossed with {@code father} (the same genome twice is selfing). */
    public static BreedingSheet of(GeneSet set, Genome mother, Genome father) {
        List<Row> rows = new ArrayList<>();
        double mixed = 0, trueBred = 1;
        for (Gene g : set.genesFor(mother.species())) {
            AllelePair m = set.pair(mother, g), f = set.pair(father, g);
            Map<AllelePair, Double> square = Breeding.geneOdds(set, mother, father, g);
            Map<String, Double> shows = new LinkedHashMap<>();
            for (Allele a : g.alleles()) {
                double p = 0;
                for (Map.Entry<AllelePair, Double> e : square.entrySet()) if (g.showing(e.getKey()).equals(a)) p += e.getValue();
                if (p > 0) shows.put(a.id(), p);
            }
            Row row = new Row(g, m, f, square, shows);
            rows.add(row);
            mixed += row.mixedChance();
            trueBred *= 1 - row.mixedChance();
        }
        double share = rows.isEmpty() ? 0 : mixed / rows.size();
        return new BreedingSheet(rows, share, rows.isEmpty() ? 1 : trueBred);
    }

    /** The children's expected hybrid vigor multiplier on {@code stat}: 1 when the set gives that stat no vigor. */
    public double vigor(GeneSet set, String stat) {
        return 1 + set.vigor().getOrDefault(stat, 0.0) * vigorShare;
    }
}
