package com.cybersicilian.exile.rules.artifact;

import java.util.Objects;
import java.util.Set;

/**
 * One row of the material table an artifact is made from (docs/progression/material-roles.md). Every material has one
 * signature role, a verb only it brings (rule 11); an artifact's trait always carries its main material's role.
 *
 * @param id    the pack material id, as its {@code #c:} tag names it ({@code silver}, {@code oak})
 * @param word  how a name says it ({@code Silver}, {@code Oak})
 * @param act   the act the material opens in; an artifact of a lower act never uses it
 * @param role  the role in words, a verb the finished item performs ({@code bane of the undead})
 * @param trait the trait id the role becomes on the artifact ({@code bane_undead}): a verb, never points
 * @param parts the parts it can fill
 */
public record ArtifactMaterial(String id, String word, int act, String role, String trait, Set<Part> parts) {
    public ArtifactMaterial {
        Objects.requireNonNull(id);
        Objects.requireNonNull(word);
        Objects.requireNonNull(role);
        Objects.requireNonNull(trait);
        if (act < 0) throw new IllegalArgumentException("act < 0: " + id);
        if (parts.isEmpty()) throw new IllegalArgumentException("a material fills at least one part: " + id);
        parts = Set.copyOf(parts);
    }

    public boolean fills(Part part) { return parts.contains(part); }
}
