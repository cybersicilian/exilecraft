package com.cybersicilian.exile.rules.character;

/**
 * A playable species, picked once at character creation (docs/characters.md). Every species has one verb and one
 * price, both carried out by its {@link Effects}; {@code culture} is the people its names are drawn from (Exile Core's
 * naming cultures). The list itself is data (Exile Core's {@code exile/characters/species.json}).
 */
public record Species(String id, String name, String text, String verb, String verbText, String price, String priceText,
                      String culture, Effects effects) {
    public Species {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("a species needs an id");
        if (verb == null || verb.isBlank()) throw new IllegalArgumentException(id + ": a species needs its one verb");
        if (effects == null) effects = Effects.NONE;
    }
}
