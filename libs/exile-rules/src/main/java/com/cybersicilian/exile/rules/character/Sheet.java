package com.cybersicilian.exile.rules.character;

import java.util.List;

/**
 * The choices made at character creation: a name, a species, a background, the boons (starting feats) and the flaws
 * taken to pay for them, and the look. {@link Creation#problem} checks one against the loaded tables.
 */
public record Sheet(String name, String species, String background, List<String> boons, List<String> flaws,
                    Appearance look) {
    public Sheet {
        name = name == null ? "" : name.strip();
        boons = List.copyOf(boons);
        flaws = List.copyOf(flaws);
        if (look == null) look = Appearance.OWN;
    }

    /** A sheet that keeps the account's own skin. */
    public Sheet(String name, String species, String background, List<String> boons, List<String> flaws) {
        this(name, species, background, boons, flaws, Appearance.OWN);
    }
}
