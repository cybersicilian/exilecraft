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
                           float health, Set<Stain> stains, boolean animal) {
        public Creature(boolean foe, boolean ally, boolean player, boolean undead, boolean arthropod,
                        float health, Set<Stain> stains) {
            this(foe, ally, player, undead, arthropod, health, stains, false);
        }

        public Creature {
            stains = stains.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(stains));
        }
    }

    /** Facts about a block. An inactive switch is different from a block with no signal state. */
    public enum Ground { ORE, LOG, RIPE_CROP, LIQUID, GROWING_CROP, WATER, LAVA, POWERED, UNPOWERED }

    public static Subject of(Creature c) { return new Subject(Optional.of(c), Set.of()); }

    public static Subject of(Set<Ground> ground) { return new Subject(Optional.empty(), ground); }

    /** Whether there is anything here to read. */
    public boolean something() { return creature.isPresent() || !ground.isEmpty(); }
}
