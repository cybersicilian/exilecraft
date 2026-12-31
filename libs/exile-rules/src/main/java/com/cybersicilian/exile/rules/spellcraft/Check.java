package com.cybersicilian.exile.rules.spellcraft;

import java.util.function.Predicate;

/**
 * The yes-or-no tests a logic card is written with (docs/progression/spellcraft.md, § 2a). One shared list for Branch,
 * Seek and Repeat; a card may carry its check inverted ("not a foe"). No numbers, no stored values.
 */
public enum Check {
    // The first eleven ordinals are already on the wire. Group by topic in the picker instead of reordering them.
    FOE(c -> c.foe()),
    ALLY(c -> c.ally()),
    PLAYER(c -> c.player()),
    UNDEAD(c -> c.undead()),
    ARTHROPOD(c -> c.arthropod()),
    /** Under half its health. */
    WOUNDED(c -> c.health() < 0.5f),
    /** Carrying any stain. */
    STAINED(c -> !c.stains().isEmpty()),
    ORE(Subject.Ground.ORE),
    LOG(Subject.Ground.LOG),
    RIPE_CROP(Subject.Ground.RIPE_CROP),
    LIQUID(Subject.Ground.LIQUID),
    ANIMAL(Subject.Creature::animal),
    WET(Stain.WET),
    OILED(Stain.OILED),
    CHILLED(Stain.CHILLED),
    BURNING(Stain.BURNING),
    SHOCKED(Stain.SHOCKED),
    BLOODY(Stain.BLOODY),
    HALLOWED(Stain.HALLOWED),
    CURSED(Stain.CURSED),
    GROWING_CROP(Subject.Ground.GROWING_CROP),
    WATER(Subject.Ground.WATER),
    LAVA(Subject.Ground.LAVA),
    POWERED(Subject.Ground.POWERED);

    public enum Group { CREATURE, STAIN, BLOCK }

    private final Group group;

    private final Predicate<Subject.Creature> creature;
    private final Subject.Ground ground;

    Check(Predicate<Subject.Creature> creature) {
        this(Group.CREATURE, creature);
    }

    Check(Stain stain) {
        this(Group.STAIN, c -> c.stains().contains(stain));
    }

    Check(Group group, Predicate<Subject.Creature> creature) {
        this.group = group;
        this.creature = creature;
        this.ground = null;
    }

    Check(Subject.Ground ground) {
        this.group = Group.BLOCK;
        this.creature = c -> false;
        this.ground = ground;
    }

    public Group group() { return group; }

    /** Whether this check reads blocks rather than creatures. */
    public boolean ofGround() { return ground != null; }

    /**
     * Whether {@code s} passes, written plain or {@code inverted}. A check reads only its own kind of subject: a
     * creature check on a block, a block check on a creature, or anything on air, fails either way.
     */
    public boolean passes(Subject s, boolean inverted) {
        // An inverted signal test needs an actual switch or power level. Do not select an arbitrary ore or crop.
        if (this == POWERED) return s.ground().contains(inverted ? Subject.Ground.UNPOWERED : ground);
        if (ground != null) return !s.ground().isEmpty() && s.ground().contains(ground) != inverted;
        return s.creature().map(c -> creature.test(c) != inverted).orElse(false);
    }

    /** The next check on the list, round to the first: how a blank card's check is turned. */
    public Check next() { return values()[(ordinal() + 1) % values().length]; }
}
