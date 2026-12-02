package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * What a logic card's {@link Check} reads (docs/progression/spellcraft.md, § 2a): the creature or block a spell
 * reached, as plain facts. Exile Core builds one from the world; the rules only read it. {@link #NOTHING} is air:
 * every check fails on it, written plain or inverted.
 */
public record Subject(Optional<Creature> creature, Set<Ground> ground) {
    public static final Subject NOTHING = new Subject(Optional.empty(), Set.of());

    public Subject {
        ground = ground.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(ground));
    }

    /** A living thing: whom it sides with, what kind it is, how hurt it is (0 to 1) and what stains it carries. */
    public record Creature(boolean foe, boolean ally, boolean player, boolean undead, boolean arthropod,
                           float health, Set<Stain> stains) {
        public Creature {
            stains = stains.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(stains));
        }
    }

    /** The block tags a check can ask about. */
    public enum Ground { ORE, LOG, RIPE_CROP, LIQUID }

    public static Subject of(Creature c) { return new Subject(Optional.of(c), Set.of()); }

    public static Subject of(Set<Ground> ground) { return new Subject(Optional.empty(), ground); }

    /** Whether there is anything here to read. */
    public boolean something() { return creature.isPresent() || !ground.isEmpty(); }
}
