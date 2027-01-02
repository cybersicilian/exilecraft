package com.cybersicilian.exile.rules.genome;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** A gene (#54): its id and the alleles it can take, the wild type first. List order breaks dominance ties. */
public record Gene(String id, List<Allele> alleles, List<String> species) {
    public Gene(String id, List<Allele> alleles) {
        this(id, alleles, List.of());
    }

    public boolean appliesTo(String organism) {
        return species.isEmpty() || species.contains(organism);
    }

    public Gene {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("gene id is blank");
        alleles = List.copyOf(alleles);
        species = List.copyOf(species);
        if (alleles.isEmpty()) throw new IllegalArgumentException("gene " + id + " has no alleles");
        Set<String> seen = new HashSet<>();
        for (Allele a : alleles) if (!seen.add(a.id())) throw new IllegalArgumentException("gene " + id + ": allele " + a.id() + " listed twice");
    }

    /** The wild type: what an organism with no recorded genes carries. */
    public Allele wild() {
        return alleles.get(0);
    }

    public Optional<Allele> allele(String alleleId) {
        for (Allele a : alleles) if (a.id().equals(alleleId)) return Optional.of(a);
        return Optional.empty();
    }

    /** An allele by id; an id this gene doesn't know (an old save, a removed allele) reads as the wild type. */
    public Allele alleleOrWild(String alleleId) {
        return allele(alleleId).orElse(wild());
    }

    /** Which of the pair shows: higher dominance, then the one listed first. */
    public Allele showing(AllelePair pair) {
        Allele a = alleleOrWild(pair.first());
        Allele b = alleleOrWild(pair.second());
        if (a.dominance() != b.dominance()) return a.dominance() > b.dominance() ? a : b;
        return alleles.indexOf(a) <= alleles.indexOf(b) ? a : b;
    }

    /** The other allele of the pair: the one carried but not showing (the same as the showing one when true-bred). */
    public Allele carried(AllelePair pair) {
        Allele shows = showing(pair);
        Allele a = alleleOrWild(pair.first());
        return a.equals(shows) ? alleleOrWild(pair.second()) : a;
    }
}
