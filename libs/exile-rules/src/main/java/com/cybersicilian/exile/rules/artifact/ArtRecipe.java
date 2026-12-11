package com.cybersicilian.exile.rules.artifact;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;

/**
 * The parts an artifact's sprite is assembled from, bottom layer first (docs/realms.md R9). Each id names a part in
 * the build-time parts library ({@link ArtLibrary} says how ids are made); {@link ArtSprite} composes them. This list
 * never names a file.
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

    /**
     * The recipe for these materials, with an engraving variant {@code 0..}{@link ArtLibrary#ENGRAVING_VARIANTS}
     * {@code -1} and the life's motif and wear; a fine one has no wear layer.
     */
    static ArtRecipe of(ArtifactForm form, List<Artifact.PartMaterial> materials, Motif motif, int variant, Wear wear) {
        List<Layer> parts = new ArrayList<>();
        for (Artifact.PartMaterial pm : materials)
            parts.add(new Layer(pm.part().art, ArtLibrary.material(form, pm.part(), pm.material().id())));
        parts.add(new Layer(ArtSlot.ENGRAVING, ArtLibrary.engraving(form, motif, variant)));
        ArtLibrary.wear(form, wear).ifPresent(w -> parts.add(new Layer(ArtSlot.WEAR, w)));
        return new ArtRecipe(parts);
    }
}
