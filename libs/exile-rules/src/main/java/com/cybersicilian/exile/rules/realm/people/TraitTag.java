package com.cybersicilian.exile.rules.realm.people;

import java.util.Set;

/** A ruler's leanings. Each biases a choice the rules make; pairs listed in {@link #opposite()} clash. */
public enum TraitTag {
    GREEDY, GENEROUS, AMBITIOUS, CONTENT, PROUD, HUMBLE, JUST, CRUEL, PIOUS, CRAFTY;

    /**
     * How well {@code a}'s leanings sit with {@code b}'s, -2..2: one up for each trait they share, one down for each
     * of {@code a}'s that {@code b} clashes with. A figure's regard for another figure, and for a player's epithet.
     */
    public static int affinity(Set<TraitTag> a, Set<TraitTag> b) {
        int score = 0;
        for (TraitTag tag : a) {
            if (b.contains(tag)) score++;
            else if (tag.opposite() != tag && b.contains(tag.opposite())) score--;
        }
        return Math.max(-2, Math.min(2, score));
    }

    /** The trait this one clashes with, or itself if none. */
    public TraitTag opposite() {
        return switch (this) {
            case GREEDY -> GENEROUS;
            case GENEROUS -> GREEDY;
            case AMBITIOUS -> CONTENT;
            case CONTENT -> AMBITIOUS;
            case PROUD -> HUMBLE;
            case HUMBLE -> PROUD;
            case JUST -> CRUEL;
            case CRUEL -> JUST;
            case PIOUS, CRAFTY -> this;
        };
    }
}
