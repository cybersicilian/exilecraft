package com.cybersicilian.exile.rules.genome;

import java.util.Optional;

/** Pure Gene Lab decisions. The machine owns stock, payment, persistence and atomic consumption. */
public final class GeneLab {
    private GeneLab() {}

    /** One allele taken from an actual donor. Species boundaries are deliberately conservative. */
    public record Sample(String species, String gene, String allele) {}

    /** Only a known, non-wild allele actually carried by the donor can be sampled. */
    public static Optional<Sample> sample(GeneSet set, Genome donor, String geneId, String alleleId) {
        return set.gene(geneId).filter(g -> g.appliesTo(donor.species()))
                .filter(g -> g.allele(alleleId).isPresent() && !g.wild().id().equals(alleleId))
                .filter(g -> set.pair(donor, g).has(alleleId))
                .map(g -> new Sample(donor.species(), geneId, alleleId));
    }

    /** Replace one selected recipient allele, retaining all other genes, line and lock. */
    public static Optional<Genome> imprint(GeneSet set, Sample sample, Genome recipient, String replace) {
        if (!recipient.species().equals(sample.species()) || recipient.locked().filter(sample.gene()::equals).isPresent())
            return Optional.empty();
        return set.gene(sample.gene()).filter(g -> g.appliesTo(recipient.species()))
                .filter(g -> g.allele(sample.allele()).isPresent() && !g.wild().id().equals(sample.allele()))
                .flatMap(g -> {
                    AllelePair pair = set.pair(recipient, g);
                    // Do not overwrite unknown legacy alleles or silently consume a no-op sample.
                    if (g.allele(pair.first()).isEmpty() || g.allele(pair.second()).isEmpty()
                            || !pair.has(replace) || replace.equals(sample.allele())) return Optional.empty();
                    String other = pair.first().equals(replace) ? pair.second() : pair.first();
                    return Optional.of(recipient.with(g.id(), AllelePair.of(other, sample.allele())));
                });
    }
}
