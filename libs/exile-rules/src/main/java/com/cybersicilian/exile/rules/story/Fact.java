package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

/** What an event rests on. Every one cites at least one, and each must be there to cite ({@link Circle#holds}). */
public sealed interface Fact {
    /** An event the history told. */
    record Told(long event) implements Fact {
    }

    /** A tie the player has. */
    record Tied(PersonId other) implements Fact {
    }

    /** Something the player did. */
    record Did(Circle.Done done) implements Fact {
    }

    /** The name their deeds have earned them. */
    record Known(String epithet) implements Fact {
    }

    /** What happened between townsfolk (Legends). */
    record Heard(Circle.Word word) implements Fact {
    }

    /** A day the calendar or a court keeps. */
    record Kept(Circle.Gathering gathering) implements Fact {
    }
}
