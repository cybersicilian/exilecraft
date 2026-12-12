package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serializable runtime stats profile of a generated {@link Artifact} (#3287, part of #1425): carries everything a
 * runtime adapter needs to turn a found heirloom into a real Tinkers tool ({@link Artifact.Legendary}), an affixed
 * accessory ({@link Artifact.Accessory}), or an active regalia item with its verb and passive affix
 * ({@link Artifact.Regalia}). Plain data with no Minecraft types.
 *
 * @param form          the artifact's form (determines kind and base item)
 * @param act           the act band it was rolled in
 * @param level         its item level within that act
 * @param rarity        its rolled rarity
 * @param traitId       the artifact trait id ({@code artifact_<material trait>} or {@code artifact_<form verb>})
 * @param traitMaterial the main material id that supplied the trait
 * @param traitText     the trait's display line
 * @param parts         the part-to-material ids in order, main part first
 * @param modifierSlots upgrade modifier slots for a legendary (1, or 2 from Act 6; 0 for non-legendaries)
 * @param affixes       accessory affixes (2 for accessories, 1 common passive for regalia, empty for legendaries)
 * @param regaliaVerb   regalia verb id ({@code command}, {@code purify}, {@code hallow}, {@code steady}, {@code recall},
 *                      {@code rally}), present only for {@link ArtifactForm.Kind#REGALIA}
 */
public record ArtifactProfile(
        ArtifactForm form,
        int act,
        int level,
        Scaling.Rarity rarity,
        String traitId,
        String traitMaterial,
        String traitText,
        List<PartSpec> parts,
        int modifierSlots,
        List<AffixSpec> affixes,
        Optional<String> regaliaVerb) {

    public ArtifactProfile {
        Objects.requireNonNull(form);
        Objects.requireNonNull(rarity);
        Objects.requireNonNull(traitId);
        Objects.requireNonNull(traitMaterial);
        Objects.requireNonNull(traitText);
        parts = List.copyOf(parts);
        affixes = List.copyOf(affixes);
        regaliaVerb = regaliaVerb == null ? Optional.empty() : regaliaVerb;
    }

    /** One part slot and the artifact material id placed in it. */
    public record PartSpec(Part part, String materialId) {
        public PartSpec {
            Objects.requireNonNull(part);
            Objects.requireNonNull(materialId);
        }
    }

    /** One pack accessory affix and the Apotheosis tier it rolls at. */
    public record AffixSpec(AccessoryAffix affix, Scaling.Rarity tier) {
        public AffixSpec {
            Objects.requireNonNull(affix);
            Objects.requireNonNull(tier);
        }
    }

    /** Extracts the runtime stats profile from a generated {@link Artifact}. */
    public static ArtifactProfile of(Artifact a) {
        Objects.requireNonNull(a);
        List<PartSpec> parts = a.materials().stream()
                .map(pm -> new PartSpec(pm.part(), pm.material().id()))
                .toList();
        int slots = 0;
        List<AffixSpec> affixes = List.of();
        Optional<String> verb = Optional.empty();
        if (a.stats() instanceof Artifact.Legendary leg) {
            slots = leg.modifierSlots();
            parts = leg.parts().stream()
                    .map(pm -> new PartSpec(pm.part(), pm.material().id()))
                    .toList();
        } else if (a.stats() instanceof Artifact.Accessory acc) {
            affixes = acc.affixes().stream()
                    .map(x -> new AffixSpec(x.affix(), x.tier()))
                    .toList();
        } else if (a.stats() instanceof Artifact.Regalia reg) {
            verb = Optional.of(reg.verb().id());
            affixes = List.of(new AffixSpec(reg.passive().affix(), reg.passive().tier()));
        }
        return new ArtifactProfile(
                a.form(), a.act(), a.level(), a.rarity(),
                a.trait().id(), a.trait().material(), a.trait().text(),
                parts, slots, affixes, verb);
    }

    public ArtifactForm.Kind kind() {
        return form.kind;
    }

    /** The material id of the first part, or {@link #traitMaterial} if parts is empty. */
    public String mainMaterialId() {
        return parts.isEmpty() ? traitMaterial : parts.get(0).materialId();
    }
}
