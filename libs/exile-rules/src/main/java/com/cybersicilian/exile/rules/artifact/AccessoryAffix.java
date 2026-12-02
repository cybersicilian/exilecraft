package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import java.util.Locale;

/**
 * The pack's accessory affixes (docs/accessories.md § Affixes): the Apotheosis affixes in the
 * {@code exile_tinkers:accessory} category, one per file in
 * {@code mods/exile-tinkers/src/main/resources/data/exile_tinkers/affixes/accessory/attribute/}. An artifact rolls
 * these, never a stat of its own; the runtime adapter applies {@link #affixId()} at the artifact's tier, and the
 * affix's own data sets the value range for that tier.
 */
public enum AccessoryAffix {
    HEARTY, SWIFT, LUCKY, STEADY, REACHING, SUREFOOTED, DEEP_BREATH, QUARRYING;

    /** The highest tier the accessory affixes define values for; an artifact's tier never goes past it. */
    public static final Scaling.Rarity TOP_TIER = Scaling.Rarity.MYTHIC;

    /** The file name, {@code deep_breath}. */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The Apotheosis affix id, {@code exile_tinkers:accessory/attribute/deep_breath}. */
    public String affixId() { return "exile_tinkers:accessory/attribute/" + id(); }

    /** The tier an affix rolls at for an artifact of this rarity: the rarity itself, at most {@link #TOP_TIER}. */
    public static Scaling.Rarity tier(Scaling.Rarity rarity) {
        return rarity.ordinal() > TOP_TIER.ordinal() ? TOP_TIER : rarity;
    }
}
