package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactForm.Family;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * One row of the material table an artifact is made from (docs/progression/material-roles.md). Every material has one
 * signature role, a verb only it brings (rule 11). The role is worded per form family it makes sense on (#1425):
 * silver is bane of the undead on a blade (it strikes them harder) and on a crown (none rises where it is kept), while
 * leather's light armour has no wording on a book, so a leather book's trait falls back to the book's own verb.
 *
 * @param id    the pack material id, as its {@code #c:} tag names it ({@code silver}, {@code oak})
 * @param word  how a name says it ({@code Silver}, {@code Oak})
 * @param act   the act the material opens in; an artifact of a lower act never uses it
 * @param role  the signature role in words, as material-roles.md says it ({@code bane of the undead})
 * @param trait the trait id the role becomes on the artifact ({@code bane_undead}): a verb, never points
 * @param uses  what the role does on each form family it applies to; a family left out has no trait from it
 * @param parts the parts it can fill
 */
public record ArtifactMaterial(String id, String word, int act, String role, String trait, Map<Family, String> uses,
                               Set<Part> parts) {
    public ArtifactMaterial {
        Objects.requireNonNull(id);
        Objects.requireNonNull(word);
        Objects.requireNonNull(role);
        Objects.requireNonNull(trait);
        if (act < 0) throw new IllegalArgumentException("act < 0: " + id);
        if (uses.isEmpty()) throw new IllegalArgumentException("a material's role applies to some family: " + id);
        if (parts.isEmpty()) throw new IllegalArgumentException("a material fills at least one part: " + id);
        uses = Map.copyOf(uses);
        parts = Set.copyOf(parts);
    }

    public boolean fills(Part part) { return parts.contains(part); }

    /** What the role does on a form of this family, if it applies there. */
    public Optional<String> use(Family family) { return Optional.ofNullable(uses.get(family)); }
}
