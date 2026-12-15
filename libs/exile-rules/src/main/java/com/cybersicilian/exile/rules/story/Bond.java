package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.UUID;

/**
 * A tie between a player's character and a figure (docs/exile-ai.md § Relationships, #1696): Legends' townsfolk ties
 * given a player's end, keyed by the character's id (Characters, #1643) as claims and standing are. One tie per pair.
 * It remembers the ending that made it ({@code questline}, {@code ending}, {@code turn}); a deed that only confirms it
 * leaves it as it was.
 */
public record Bond(UUID player, PersonId other, Kind kind, String questline, String ending, int turn) {
    /**
     * Friend and rival come from deeds; sworn from a house's title (in a figure's service); nemesis is a rival wronged
     * again. Couple, mentor and apprentice are Legends' (a family's marriage, a trade taught: {@link Tutelage}) and
     * deeds leave them be until they wrong one. The kind names what the figure is to the character: a {@code MENTOR}
     * taught them, an {@code APPRENTICE} was taught by them.
     */
    public enum Kind {
        FRIEND, RIVAL, COUPLE, MENTOR, APPRENTICE, SWORN, NEMESIS;

        /** Whether the figure wishes the player well. */
        public boolean warm() {
            return this != RIVAL && this != NEMESIS;
        }
    }
}
