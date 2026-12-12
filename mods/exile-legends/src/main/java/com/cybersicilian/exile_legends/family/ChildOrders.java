package com.cybersicilian.exile_legends.family;

import java.util.Optional;
import java.util.UUID;

/**
 * A player's grown children take simple orders from them (#3357, after MCA's children who follow): follow, stay, or go
 * back to their own lives. The orders themselves are the Command Post's (exile-command's standing orders), so a child
 * following is a unit walking to its parent and a child staying is a unit holding; no second order system. No
 * Minecraft types.
 *
 * <p>Rules: only a parent orders, and only once the child has come of age ({@link FamilyRules#CHILD_DAYS}). It costs
 * nothing: kin are not hired, so day hire (#2516) and its wage don't apply. A child keeps their trade and station; an
 * order only takes them from it until they are let go.
 */
public final class ChildOrders {
    /** Blocks a following child lets their parent get ahead before walking after them. */
    public static final double FOLLOW_NEAR = 3;
    /** Past this many blocks the child has lost their parent and holds where they are until the parent comes back. */
    public static final double FOLLOW_LOST = 48;

    /** What the child was last told. FREE is their own life (no standing order). */
    public enum Mode {
        FREE, FOLLOW, STAY;

        /** The next order a sneak-use gives: follow, then stay, then free again. */
        public Mode next() {
            return switch (this) {
                case FREE -> FOLLOW;
                case FOLLOW -> STAY;
                case STAY -> FREE;
            };
        }

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** The saved form back to a mode; anything unknown is FREE. */
        public static Mode of(String key) {
            for (Mode m : values()) if (m.key().equals(key)) return m;
            return FREE;
        }
    }

    /** What a following child does this beat. */
    public enum Step { WAIT, CATCH_UP, LOST }

    private ChildOrders() {}

    /**
     * Why {@code parent} (a character) can't order {@code child}, or empty when they can: "not_yours" for anyone not
     * their child in the tree (other handlers then take the use), "too_young" for a child not yet of age.
     */
    public static Optional<String> refuses(UUID parent, UUID child, FamilyTree tree, boolean stillAChild) {
        if (!tree.parents(child).contains(parent)) return Optional.of("not_yours");
        if (stillAChild) return Optional.of("too_young");
        return Optional.empty();
    }

    /** A following child {@code distance} blocks from their parent (in the same world; else lost). */
    public static Step step(double distance, boolean sameWorld) {
        if (!sameWorld || distance > FOLLOW_LOST) return Step.LOST;
        return distance > FOLLOW_NEAR ? Step.CATCH_UP : Step.WAIT;
    }
}
