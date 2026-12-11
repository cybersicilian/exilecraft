package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtRecipe.Motif;
import com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The parts library an {@link ArtRecipe} names (docs/realms.md R9, #1425): what each part is called, and every part a
 * form needs with a given material table. Each part is drawn once per material at build time (no recolours) as a
 * full {@link ArtSprite#SIZE}-pixel square with the part already in its place on the form's layout, so assembling a
 * sprite is only stacking layers ({@link ArtSprite}). {@code tools/artifacts/} draws, fits and checks the library from
 * the list {@link #required} gives; nothing here names a file or a mod.
 *
 * <ul>
 *   <li>{@code <form>/<part>/<material>}: a part in one material ({@code blade/head/silver}).</li>
 *   <li>{@code <form>/engraving/<motif>_<n>}: an engraving, {@link #ENGRAVING_VARIANTS} drawings of each motif.</li>
 *   <li>{@code <form>/wear/<state>}: how worn it looks; {@link Wear#FINE} is no layer at all.</li>
 * </ul>
 */
public final class ArtLibrary {
    /** Drawings of each engraving motif per form, so two artifacts of one form and life differ. */
    public static final int ENGRAVING_VARIANTS = 4;

    private ArtLibrary() {}

    /** A part in one material. */
    public static String material(ArtifactForm form, Part part, String material) {
        return form.id() + "/" + part.id() + "/" + material;
    }

    /** One drawing of an engraving motif, {@code variant} in {@code 0..ENGRAVING_VARIANTS-1}. */
    public static String engraving(ArtifactForm form, Motif motif, int variant) {
        if (variant < 0 || variant >= ENGRAVING_VARIANTS) throw new IllegalArgumentException("variant " + variant);
        return form.id() + "/engraving/" + motif.name().toLowerCase(Locale.ROOT) + "_" + variant;
    }

    /** The wear layer for a state; none for a fine one. */
    public static Optional<String> wear(ArtifactForm form, Wear wear) {
        return wear == Wear.FINE ? Optional.empty()
                : Optional.of(form.id() + "/wear/" + wear.name().toLowerCase(Locale.ROOT));
    }

    /**
     * Every part a recipe of {@code form} can name with {@code table}, in drawing order: each part of the form (and a
     * gem where it takes one) in every material that fills it, then the engravings, then the wear. A material of any
     * act is listed, since the library serves every act.
     */
    public static List<String> required(ArtifactForm form, List<ArtifactMaterial> table) {
        List<String> out = new ArrayList<>();
        List<Part> parts = new ArrayList<>(form.parts);
        if (form.takesGem) parts.add(Part.GEM);
        for (Part p : parts)
            for (ArtifactMaterial m : table)
                if (m.fills(p)) out.add(material(form, p, m.id()));
        for (Motif motif : Motif.values())
            for (int v = 0; v < ENGRAVING_VARIANTS; v++) out.add(engraving(form, motif, v));
        for (Wear w : Wear.values()) wear(form, w).ifPresent(out::add);
        return out;
    }

    /** {@link #required(ArtifactForm, List)} for every form. */
    public static Map<ArtifactForm, List<String>> required(List<ArtifactMaterial> table) {
        Map<ArtifactForm, List<String>> out = new EnumMap<>(ArtifactForm.class);
        for (ArtifactForm f : ArtifactForm.values()) out.put(f, required(f, table));
        return out;
    }

    /** The layer a library id is drawn on, from its part segment ({@code blade/head/silver} is a head). */
    public static ArtSlot slot(String id) {
        String[] seg = id.split("/");
        if (seg.length != 3) throw new IllegalArgumentException("not a parts library id: " + id);
        return switch (seg[1]) {
            case "engraving" -> ArtSlot.ENGRAVING;
            case "wear" -> ArtSlot.WEAR;
            default -> Part.valueOf(seg[1].toUpperCase(Locale.ROOT)).art;
        };
    }

    /**
     * What to draw when {@code id} is not in the library yet: an engraving's first drawing of the same motif. A
     * material part has none: another material's drawing would be a recolour, so the sprite goes without it and the
     * assembler reports it.
     */
    public static Optional<String> fallback(String id) {
        int cut = id.lastIndexOf('_');
        if (!id.contains("/engraving/") || cut < 0 || id.endsWith("_0")) return Optional.empty();
        return Optional.of(id.substring(0, cut) + "_0");
    }
}
