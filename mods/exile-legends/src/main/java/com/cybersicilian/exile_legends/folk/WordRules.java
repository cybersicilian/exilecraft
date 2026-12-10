package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile.rules.folk.Word;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The parts of word getting around that need no world ({@link WordHooks} is the world side): what a deed is called,
 * its line's key, how close a tie carries word, and hearsay's capped pull on regard. Kept free of Minecraft classes so
 * Legends' unit tests can load it.
 */
public final class WordRules {
    private WordRules() {}

    /** The deed's key, as the lines name it: the Commons event in lower case ("liked_gift"). */
    public static String deed(Relationship.Event e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    /** {@code exile_legends.word.<deed>.done} first-hand, {@code .heard} otherwise. */
    public static String key(String deed, boolean firstHand) {
        return "exile_legends.word." + deed + (firstHand ? ".done" : ".heard");
    }

    /** How close a tie carries word: a couple as kin, makers and friends as friends, rivals not at all. */
    static Grapevine.Closeness closeness(Tie.Kind kind) {
        return switch (kind) {
            case COUPLE -> Grapevine.Closeness.KIN;
            case FRIEND, MENTOR, APPRENTICE -> Grapevine.Closeness.FRIEND;
            case RIVAL -> Grapevine.Closeness.RIVAL;
        };
    }

    /** The deed an Introduction is carried as (Gossip 70): a townsperson who likes a character sends word ahead. */
    public static final String INTRODUCED = "introduced";

    /**
     * Name Drop (Gossip): what naming a townsperson who likes you is worth to the one you tell, as a friend's word of
     * how they feel ({@link Grapevine.Closeness#FRIEND}'s share). Nothing unless they like you (friendly or better).
     */
    public static int nameDrop(int friendRegard) {
        if (friendRegard < Relationship.Level.FRIENDLY.from) return 0;
        return Grapevine.heardRegard(friendRegard, Grapevine.Closeness.FRIEND, 1);
    }

    /**
     * Introductions (Gossip 70): the word a townsperson who likes a character sends ahead with a merchant, as if first
     * done to them: the next town hears it as a friend's word of their regard. Empty unless they like the character.
     */
    public static Optional<Word> introduction(UUID character, UUID liker, String likerName, int regard, String place, long day) {
        if (regard < Relationship.Level.FRIENDLY.from) return Optional.empty();
        return Optional.of(Word.firstHand(character, INTRODUCED, regard, liker, likerName, place, day));
    }

    /** Hearsay moves regard, never past its cap from the first impression. True when it moved. */
    static boolean hear(Townsperson p, UUID player, int delta) {
        int before = p.relationship(player);
        int after = Grapevine.hearsay(before, Relationship.firstImpression.of(p, player), delta);
        if (after == before) return false;
        p.relationships.put(player, after);
        return true;
    }
}
