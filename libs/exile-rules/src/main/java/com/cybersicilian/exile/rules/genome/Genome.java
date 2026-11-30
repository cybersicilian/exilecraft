package com.cybersicilian.exile.rules.genome;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One organism's genes (#54): its species (a crop's block id, later a bee species or a breed), its two alleles for
 * each gene it carries, and the name of the line it belongs to when a breeder named one. A gene missing from
 * {@code genes} is two copies of that gene's wild type ({@link GeneSet#pair}).
 */
public record Genome(String species, Map<String, AllelePair> genes, Optional<String> line) {
    public Genome {
        Objects.requireNonNull(species, "species");
        genes = Collections.unmodifiableMap(new TreeMap<>(genes));
        line = line.filter(s -> !s.isBlank());
    }

    public Genome(String species, Map<String, AllelePair> genes) {
        this(species, genes, Optional.empty());
    }

    public Genome named(String newLine) {
        return new Genome(species, genes, Optional.ofNullable(newLine));
    }

    public Genome unnamed() {
        return new Genome(species, genes, Optional.empty());
    }

    public Genome with(String gene, AllelePair pair) {
        Map<String, AllelePair> next = new TreeMap<>(genes);
        next.put(gene, pair);
        return new Genome(species, next, line);
    }
}
