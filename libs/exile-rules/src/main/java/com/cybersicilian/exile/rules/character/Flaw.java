package com.cybersicilian.exile.rules.character;

import java.util.Set;

/**
 * A flaw: a background's drawback, or a trait taken at creation to pay for a boon (docs/characters.md). Its
 * {@link Effects} carry it out; a flaw whose effects do nothing in play is shown on its background but never offered
 * as a trait, so no point is ever free.
 *
 * @param spares the species it would never bite (a Cinderborn can't be burn-scarred), by id: they can't take it
 */
public record Flaw(String id, String name, String text, Effects effects, Set<String> spares, String family) {
    public Flaw(String id, String name, String text, Effects effects, Set<String> spares) {
        this(id, name, text, effects, spares, "");
    }

    public Flaw {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("a flaw needs an id");
        if (family == null) family = "";
        if (effects == null) effects = Effects.NONE;
        spares = spares == null ? Set.of() : Set.copyOf(spares);
    }

    /** A flaw that bites every species. */
    public Flaw(String id, String name, String text, Effects effects) { this(id, name, text, effects, Set.of()); }

    /** Whether it can be taken as a trait: it acts in play. */
    public boolean pickable() { return effects.acts(); }

    /** Whether a species can take it as a trait: it acts in play, on that species too. */
    public boolean pickable(String species) { return pickable() && !spares.contains(species); }
}
