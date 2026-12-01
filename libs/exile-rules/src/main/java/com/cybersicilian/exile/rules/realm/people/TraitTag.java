package com.cybersicilian.exile.rules.realm.people;

/** A ruler's leanings. Each biases a choice the rules make; pairs listed in {@link #opposite()} clash. */
public enum TraitTag {
    GREEDY, GENEROUS, AMBITIOUS, CONTENT, PROUD, HUMBLE, JUST, CRUEL, PIOUS, CRAFTY;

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
