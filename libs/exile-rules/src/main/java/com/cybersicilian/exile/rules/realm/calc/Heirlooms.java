package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.ArtifactGenerator;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterial;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterials;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest;
import com.cybersicilian.exile.rules.artifact.Part;
import com.cybersicilian.exile.rules.realm.model.Artifact;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The bridge from a realm heirloom to the artifact generator (docs/realms.md R9): what a commission records (form,
 * material tag, maker, house, year) and the world seed are all {@link ArtifactGenerator} needs, so every reader
 * (the Chronicle, the Archive, the loot that turns up in a ruin) names the same heirloom the same way:
 * {@code Nevarven, the Silver Chalice of Greymantle}. Its main part is always the heirloom's own material.
 */
public final class Heirlooms {
    private Heirlooms() {
    }

    /** A {@code #c:} tag in words, the artifact table's word where it has one: {@code #c:ingots/lead} is Lead. */
    public static String word(String tag) {
        String id = id(tag);
        return ArtifactMaterials.STARTER.stream().filter(m -> m.id().equals(id)).map(ArtifactMaterial::word)
                .findFirst().orElseGet(() -> capital(id.replace('_', ' ')));
    }

    /** The generator's form for a realm form; a relic is a chalice. */
    public static ArtifactForm form(Artifact.Form f) {
        return switch (f) {
            case CROWN -> ArtifactForm.CROWN;
            case BLADE -> ArtifactForm.BLADE;
            case BANNER -> ArtifactForm.BANNER;
            case RING -> ArtifactForm.RING;
            case RELIC -> ArtifactForm.CHALICE;
        };
    }

    /**
     * The request for this heirloom. {@code year} is in years before the Wake (positive before it); {@code maker} and
     * {@code house} are names as the reader renders them.
     */
    public static ArtifactRequest request(Artifact a, long worldSeed, String maker, String house, int year) {
        return request(a, worldSeed, maker, house, year, List.of());
    }

    /** The request with the deeds of its life its epithet may be drawn from (the story's pick, #1658). */
    public static ArtifactRequest request(Artifact a, long worldSeed, String maker, String house, int year,
                                          List<ArtifactRequest.LifeEvent> life) {
        long seed = worldSeed * 0x9E3779B97F4A7C15L + a.id().v();
        return new ArtifactRequest(seed, Optional.of(form(a.form())), main(a).act(), maker, house, year, life);
    }

    /** The generated heirloom, its main part of its own material and its other parts from the starter table. */
    public static com.cybersicilian.exile.rules.artifact.Artifact generate(Artifact a, long worldSeed, String maker,
                                                                         String house, int year) {
        return generate(a, worldSeed, maker, house, year, List.of());
    }

    /** The generated heirloom, its epithet drawn from {@code life} (R9's naming: its most telling deed). */
    public static com.cybersicilian.exile.rules.artifact.Artifact generate(Artifact a, long worldSeed, String maker,
                                                                         String house, int year,
                                                                         List<ArtifactRequest.LifeEvent> life) {
        return ArtifactGenerator.generate(request(a, worldSeed, maker, house, year, life), table(a));
    }

    /** The starter table with this heirloom's material as the only one for its form's main part. */
    public static List<ArtifactMaterial> table(Artifact a) {
        Part mainPart = form(a.form()).mainPart();
        List<ArtifactMaterial> out = new ArrayList<>();
        out.add(main(a));
        ArtifactMaterials.STARTER.stream().filter(m -> !m.fills(mainPart)).forEach(out::add);
        return out;
    }

    private static ArtifactMaterial main(Artifact a) {
        Part mainPart = form(a.form()).mainPart();
        String id = id(a.materialTag());
        Optional<ArtifactMaterial> known = ArtifactMaterials.STARTER.stream().filter(m -> m.id().equals(id))
                .findFirst();
        Set<Part> parts = EnumSet.of(mainPart);
        known.ifPresent(m -> parts.addAll(m.parts()));
        return known.map(m -> new ArtifactMaterial(m.id(), m.word(), m.act(), m.role(), m.trait(), m.uses(), parts))
                .orElseGet(() -> new ArtifactMaterial(id, word(a.materialTag()), 0,
                        "the mark of the hands that made it", id,
                        Map.of(form(a.form()).family, "the mark of the hands that made it"), parts));
    }

    private static String id(String tag) {
        String t = tag.startsWith("#") ? tag.substring(1) : tag;
        return t.substring(Math.max(t.lastIndexOf('/'), t.lastIndexOf(':')) + 1).toLowerCase(Locale.ROOT);
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
