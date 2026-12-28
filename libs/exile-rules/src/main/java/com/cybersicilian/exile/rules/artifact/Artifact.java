package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import java.util.List;

/**
 * A generated artifact (docs/realms.md R9): what it is, what it is made of, what it is called, what happened to it,
 * what it does and how it is drawn. Plain data, with no Minecraft types; a runtime adapter turns {@link #stats} into
 * a real Tinkers item, an accessory or a relic, {@link #trait} into its material's verb, and {@link #art} into a
 * sprite.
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
 * @param trait     its artifact trait: its main material's role worded for its form, else its form's verb
 * @param stats     what it does, by its form's kind
 * @param history   its history, one sentence per event, oldest first
 * @param power     active ability and the remembered deed
 * @param art       the parts its sprite is assembled from
 */
public record Artifact(String id, ArtifactForm form, int act, int level, Scaling.Rarity rarity,
                       List<PartMaterial> materials, String name, String epithet, String title, Trait trait,
                       Stats stats, List<String> history, ArtRecipe art, HeirloomPower.Roll power) {
    public Artifact {
        materials = List.copyOf(materials);
        history = List.copyOf(history);
    }

    /** The main part's material. */
    public ArtifactMaterial mainMaterial() { return materials.get(0).material(); }

    /** One part and the material in it. */
    public record PartMaterial(Part part, ArtifactMaterial material) {}

    /**
     * The artifact trait (#1425): the main material's signature role as worded for the form's family (rule 11), or
     * the form's own verb where that role has no wording there.
     *
     * @param id       {@code artifact_} plus the material's trait id, or plus the form's verb id on the fallback
     * @param material the main material
     * @param text     a line that carries the role's wording, or the form's verb
     */
    public record Trait(String id, String material, String text) {}

    /**
     * One of the pack's accessory affixes at an Apotheosis tier; the affix's own data gives the value for that tier.
     * An artifact adds no stat channel of its own: its material's verb is its {@link Trait}, never a number.
     *
     * @param affix  which accessory affix
     * @param tier   the tier it rolls at, never above the artifact's rarity or {@link AccessoryAffix#TOP_TIER}
     * @param source the form it was rolled from
     */
    public record Affix(AccessoryAffix affix, Scaling.Rarity tier, String source) {}

    /** What an artifact does; one shape per {@link ArtifactForm.Kind}. */
    public sealed interface Stats permits Legendary, Accessory, Regalia {}

    /**
     * A legendary under the prefab contract: a real Tinkers item with these parts' materials (their own traits come
     * with them), the artifact trait, and fewer modifier slots than a crafted tool.
     */
    public record Legendary(List<PartMaterial> parts, int modifierSlots) implements Stats {
        public Legendary { parts = List.copyOf(parts); }
    }

    /** An accessory: two different affixes from its form's pool, at the artifact's tier. */
    public record Accessory(List<Affix> affixes) implements Stats {
        public Accessory { affixes = List.copyOf(affixes); }
    }

    /** A relic: one verb, and a small passive (one affix at the lowest tier). */
    public record Regalia(ArtifactForm.Verb verb, String text, Affix passive) implements Stats {}
}
