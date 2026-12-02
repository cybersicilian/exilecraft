package com.cybersicilian.exile.rules.character;

/**
 * A flaw: a background's drawback, or a trait taken at creation to pay for a boon (docs/characters.md). Its
 * {@link Effects} carry it out; a flaw whose effects do nothing in play is shown on its background but never offered
 * as a trait, so no point is ever free.
 */
public record Flaw(String id, String name, String text, Effects effects) {
    public Flaw {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("a flaw needs an id");
        if (effects == null) effects = Effects.NONE;
    }

    /** Whether it can be taken as a trait: it acts in play. */
    public boolean pickable() { return effects.acts(); }
}
