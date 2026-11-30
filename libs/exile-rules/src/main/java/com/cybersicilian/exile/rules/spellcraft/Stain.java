package com.cybersicilian.exile.rules.spellcraft;

/**
 * What clings to a creature after a spell, a liquid or the weather touched it (Noita's stains; docs/progression/
 * spellcraft.md, Stains and liquids). Chilled and Burning are vanilla's own freeze and fire meters; the rest are
 * Exile Core mob effects. Frozen isn't a stain: it's a full freeze meter. Used by spells, Tinkers weapons, alchemy
 * coatings, weather and mobs alike.
 */
public enum Stain {
    WET, OILED, CHILLED, BURNING, SHOCKED, BLOODY, HALLOWED, CURSED;

    /** Whether vanilla already tracks this one (freeze ticks, fire ticks) rather than an Exile mob effect. */
    public boolean vanilla() {
        return this == CHILLED || this == BURNING;
    }
}
