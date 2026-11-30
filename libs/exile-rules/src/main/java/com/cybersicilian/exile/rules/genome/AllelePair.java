package com.cybersicilian.exile.rules.genome;

import java.util.Objects;

/**
 * An organism's two alleles for one gene, by id. The pair is unordered: it is kept with the smaller id first, so
 * {@code of("a", "b")} and {@code of("b", "a")} are the same genotype and compare equal.
 */
public record AllelePair(String first, String second) {
    public AllelePair {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        if (first.compareTo(second) > 0) {
            String t = first;
            first = second;
            second = t;
        }
    }

    public static AllelePair of(String a, String b) {
        return new AllelePair(a, b);
    }

    /** Two copies of one allele. */
    public static AllelePair twice(String id) {
        return new AllelePair(id, id);
    }

    /** Both alleles the same: this gene breeds true. */
    public boolean homozygous() {
        return first.equals(second);
    }

    public boolean has(String allele) {
        return first.equals(allele) || second.equals(allele);
    }
}
