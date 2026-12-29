package com.cybersicilian.exile.rules.character;

/** One quoted change to a character. A forfeit removes a held boon, otherwise the character gains a flaw. */
public record TraitPrice(boolean forfeit, String id, String name, String effect, String group) {}
