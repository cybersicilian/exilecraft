package com.cybersicilian.exile.rules.spellcraft;

import java.util.Locale;
import java.util.Optional;

/**
 * The nine Iron's schools and Exilecraft's utility school Artifice (docs/progression/magic-by-act.md, fix 2), with the act each opens at
 * (the scroll forge's reagent tags) and the stain its words leave (docs/progression/spellcraft.md, Stains). Ars
 * Nouveau's glyphs map onto these through the one glyph-school table ({@code exile_core/spellcraft/glyph_schools.json},
 * generated from {@code tools/progression/generators/ars/ars_data.py}).
 */
public enum School {
    EVOCATION(1, null),
    LIGHTNING(1, Stain.SHOCKED),
    ICE(2, Stain.CHILLED),
    NATURE(2, null),
    HOLY(2, Stain.HALLOWED),
    FIRE(4, Stain.BURNING),
    BLOOD(5, Stain.BLOODY),
    ELDRITCH(6, Stain.CURSED),
    ENDER(8, null),
    ARTIFICE(1, null);

    private final int openAct;
    private final Stain leaves;

    School(int openAct, Stain leaves) {
        this.openAct = openAct;
        this.leaves = leaves;
    }

    /** The act this school opens at (its reagent becomes reachable). */
    public int openAct() { return openAct; }

    /** The stain this school's words leave on what they hit, if any. */
    public Optional<Stain> leaves() { return Optional.ofNullable(leaves); }

    /** Lowercase id, also the native schools' path ({@code irons_spellbooks:<id>}), also our lowercase id. */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The school with this id ({@code fire}, or {@code irons_spellbooks:fire}), if any. */
    public static Optional<School> byId(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        for (School s : values()) if (s.id().equals(path)) return Optional.of(s);
        return Optional.empty();
    }
}
