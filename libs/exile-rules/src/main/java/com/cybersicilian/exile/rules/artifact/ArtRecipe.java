package com.cybersicilian.exile.rules.artifact;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The parts an artifact's sprite is assembled from, bottom layer first (docs/realms.md R9). Each id names a part in
 * the build-time parts library: {@code <form>/<part>/<material>} for a material part, {@code <form>/engraving/<motif>}
 * and {@code <form>/wear/<state>} for the rest. The assembler composes them; this list never names a file.
 */
public record ArtRecipe(List<Layer> layers) {
    public ArtRecipe {
        layers = layers.stream().sorted(Comparator.comparing(Layer::slot)).toList();
    }

    /** One part of the sprite. */
    public record Layer(ArtSlot slot, String part) {}

    /** The engraving motif a life gives: its first notable deed, or the house's mark. */
    public enum Motif { HOUSE_MARK, BATTLE, KNOT, CHAIN, STAR }

    /** How worn it looks after its life. */
    public enum Wear { FINE, WORN, BATTERED, TARNISHED }

    /** The recipe for these materials, with an engraving variant {@code 0..3} and the life's motif and wear. */
    static ArtRecipe of(ArtifactForm form, List<Artifact.PartMaterial> materials, Motif motif, int variant, Wear wear) {
        String f = form.id();
        List<Layer> parts = new ArrayList<>();
        for (Artifact.PartMaterial pm : materials)
            parts.add(new Layer(pm.part().art, f + "/" + pm.part().id() + "/" + pm.material().id()));
        parts.add(new Layer(ArtSlot.ENGRAVING, f + "/engraving/" + motif.name().toLowerCase(Locale.ROOT) + "_" + variant));
        parts.add(new Layer(ArtSlot.WEAR, f + "/wear/" + wear.name().toLowerCase(Locale.ROOT)));
        return new ArtRecipe(parts);
    }
}
