package com.cybersicilian.exile.rules.character;

import java.util.List;
import java.util.Map;

/**
 * The choices made at character creation: a name, a species, a background (the class), an origin (the sheet's
 * Background page, the life before the pod; empty on sheets from before it), the boons (starting feats) and the flaws
 * taken to pay for them, the look, the clothes worn in the vanity places, by place ({@link Garment#PLACES}), and
 * whether the sleeper has one pattern only (its first death is final: no pod rebuilds it; docs/characters.md).
 * {@link Creation#problem} checks one against the loaded tables.
 */
public record Sheet(String name, String species, String background, String origin, List<String> boons, List<String> flaws,
                    Appearance look, Map<String, Garment> clothes, boolean onePattern) {
    public Sheet {
        name = name == null ? "" : name.strip();
        if (origin == null) origin = "";
        boons = List.copyOf(boons);
        flaws = List.copyOf(flaws);
        if (look == null) look = Appearance.OWN;
        clothes = clothes == null ? Map.of() : Map.copyOf(clothes);
    }

    /** A sheet whose sleeper the pods rebuild after a death, as every sleeper's is by default. */
    public Sheet(String name, String species, String background, String origin, List<String> boons, List<String> flaws,
                 Appearance look, Map<String, Garment> clothes) {
        this(name, species, background, origin, boons, flaws, look, clothes, false);
    }

    /** A sheet with no origin picked. */
    public Sheet(String name, String species, String background, List<String> boons, List<String> flaws,
                 Appearance look, Map<String, Garment> clothes) {
        this(name, species, background, "", boons, flaws, look, clothes);
    }

    /** A sheet that keeps the account's own skin and wears no clothes in its vanity places. */
    public Sheet(String name, String species, String background, List<String> boons, List<String> flaws) {
        this(name, species, background, "", boons, flaws, Appearance.OWN, Map.of());
    }
}
