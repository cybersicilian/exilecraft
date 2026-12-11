package com.cybersicilian.exile.rules.artifact;

import java.util.Locale;

/**
 * The layers of an artifact's sprite, bottom to top (docs/realms.md R9). A runtime assembler draws one part from the
 * PixelLab parts library per entry of an {@link ArtRecipe}, in this order. The library is drawn per material at build
 * time (no recolours); nothing here names an image.
 */
public enum ArtSlot {
    BODY, HEAD, GRIP, GEM, ENGRAVING, WEAR;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** Whether the layer is cut into what is beneath it (an engraving, wear), so it is clipped to that ink. */
    public boolean overlay() { return this == ENGRAVING || this == WEAR; }
}
