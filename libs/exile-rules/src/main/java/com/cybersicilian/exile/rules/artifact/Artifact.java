package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import java.util.List;

/**
 * A generated artifact (docs/realms.md R9): what it is, what it is made of, what it is called, what happened to it,
 * what it does and how it is drawn. Plain data, with no Minecraft types; a runtime adapter turns {@link #stats} into
 * a real Tinkers item, an accessory or a relic, and {@link #art} into a sprite.
 *
 * @param id        a stable id from the seed ({@code artifact_...})
 * @param form      what it is
 * @param act       the act band it was rolled in
 * @param level     its item level, inside that act's band ({@link Scaling#ACT_BANDS})
 * @param rarity    its rarity, never above what {@link #level} allows
 * @param materials the material in each part, main part first
 * @param name      its own name ({@code Belarth})
 * @param epithet   what it is known as ({@code the Silver Crown of Ashford})
 * @param title     the name as shown ({@code Belarth, the Silver Crown of Ashford}), within the anvil's limit
 * @param trait     its artifact trait: always its main material's role
 * @param stats     what it does, by its form's kind
 * @param history   its history, one sentence per event, oldest first
 * @param art       the parts its sprite is assembled from
 */
public record Artifact(String id, ArtifactForm form, int act, int level, Scaling.Rarity rarity,
                       List<PartMaterial> materials, String name, String epithet, String title, Trait trait,
                       Stats stats, List<String> history, ArtRecipe art) {
    public Artifact {
        materials = List.copyOf(materials);
        history = List.copyOf(history);
    }

    /** The main part's material. */
    public ArtifactMaterial mainMaterial() { return materials.get(0).material(); }

    /** One part and the material in it. */
    public record PartMaterial(Part part, ArtifactMaterial material) {}

    /**
     * The artifact trait, from the main material's signature role (rule 11).
     *
     * @param id       {@code artifact_} plus the material's trait id
     * @param material the material it comes from
     * @param text     a line that carries the material's role
     */
    public record Trait(String id, String material, String text) {}

    /**
     * An affix in points: one point is what one attribute pick at a level gives ({@link
     * com.cybersicilian.exile.rules.Attribute}), or one step of a material trait.
     *
     * @param stat   an attribute id, or a material's trait id
     * @param points how many steps
     * @param source the form or material it was rolled from
     */
    public record Affix(String stat, int points, String source) {}

    /** What an artifact does; one shape per {@link ArtifactForm.Kind}. */
    public sealed interface Stats permits Legendary, Accessory, Regalia {}

    /**
     * A legendary under the prefab contract: a real Tinkers item with these parts' materials (their own traits come
     * with them), the artifact trait, and fewer modifier slots than a crafted tool.
     */
    public record Legendary(List<PartMaterial> parts, int modifierSlots) implements Stats {
        public Legendary { parts = List.copyOf(parts); }
    }

    /** An accessory: a form affix and a material affix, rolled inside the act's cap. */
    public record Accessory(List<Affix> affixes) implements Stats {
        public Accessory { affixes = List.copyOf(affixes); }
    }

    /** A relic: one verb, and a small passive. */
    public record Regalia(ArtifactForm.Verb verb, String text, Affix passive) implements Stats {}
}
