package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.EnumSet;
import java.util.Set;

import static com.cybersicilian.exile.rules.story.Mood.*;

/**
 * The human question a questline puts (docs/quest-script.md § Variety). It picks which roads open ({@link Arcs}), so
 * two questlines of one archetype play differently, and which moods can tell it. {@link Tellings} says which tenors a
 * lead's facts allow.
 */
public enum Tenor {
    DUTY(GRAND, GRIM, HOPEFUL, WRY),
    AMBITION(GRAND, WRY, BITTER, FARCE),
    GREED(WRY, FARCE, BITTER, EERIE),
    GRIEF(TENDER, BITTER, EERIE, GRIM),
    REVENGE(GRIM, BITTER, EERIE, GRAND),
    MERCY(TENDER, HOPEFUL, BITTER, WRY),
    DEBT(WRY, BITTER, TENDER, FARCE),
    TRUTH(EERIE, GRIM, WRY, HOPEFUL),
    BELONGING(HOPEFUL, TENDER, WRY, GRAND),
    FAITH(EERIE, HOPEFUL, GRAND, GRIM);

    private final Set<Mood> moods;

    Tenor(Mood first, Mood... rest) {
        this.moods = EnumSet.of(first, rest);
    }

    /** The moods that can tell it, before the facts have their say. */
    Set<Mood> moods() { return moods; }

    /** The tenor a trait leans to: a greedy patron makes it greed. */
    static Tenor of(TraitTag t) {
        return switch (t) {
            case GREEDY -> GREED;
            case GENEROUS -> MERCY;
            case AMBITIOUS, CRAFTY -> AMBITION;
            case CONTENT -> BELONGING;
            case PROUD -> DUTY;
            case HUMBLE -> DEBT;
            case JUST -> TRUTH;
            case CRUEL -> REVENGE;
            case PIOUS -> FAITH;
        };
    }
}
