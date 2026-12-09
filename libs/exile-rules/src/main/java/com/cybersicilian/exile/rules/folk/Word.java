package com.cybersicilian.exile.rules.folk;

import java.util.Objects;
import java.util.UUID;

/**
 * Something a townsperson knows a player's character did (docs/townsfolk-and-merchants.md § Word gets around): done to
 * them or to their town ({@code hops} 0), or heard from someone who knew it (1, or 2 for word of word). Keyed by the
 * character (Characters.id), never the account. Pure; {@link Grapevine} passes it on.
 *
 * @param player      the character it is about
 * @param deed        what they did, the key the line is picked by ("liked_gift", "defended_town")
 * @param regard      what the deed did to the regard of the one it was done to, signed (-100 to 100)
 * @param subject     the townsperson it was done to
 * @param subjectName their name as it is said ("Mara Reed")
 * @param place       the town it was done in, by name ("Saltmarsh"), "" when they had none
 * @param day         the day it was done (Legends days)
 * @param hops        0 first-hand, 1 heard from one who had it first-hand, 2 heard from one who heard it
 * @param teller      who it was heard from, null first-hand
 * @param told        whether the one who holds it has said it to the player yet
 */
public record Word(UUID player, String deed, int regard, UUID subject, String subjectName, String place, long day,
                   int hops, UUID teller, boolean told) {
    public Word {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(deed, "deed");
        Objects.requireNonNull(subject, "subject");
        regard = Math.max(-100, Math.min(100, regard));
        subjectName = subjectName == null ? "" : subjectName;
        place = place == null ? "" : place;
        hops = Math.max(0, hops);
    }

    /** First-hand: the deed as the one it was done to holds it. */
    public static Word firstHand(UUID player, String deed, int regard, UUID subject, String subjectName, String place,
                                 long day) {
        return new Word(player, deed, regard, subject, subjectName, place, day, 0, null, false);
    }

    /** The same deed: one player, one kind of deed, one day, one town. A whole town's deed is one deed for all of it. */
    public boolean sameDeed(Word o) {
        return player.equals(o.player) && deed.equals(o.deed) && day == o.day && place.equals(o.place);
    }

    /** As it reaches someone who hears it from {@code from}. */
    public Word passedOn(UUID from) {
        return new Word(player, deed, regard, subject, subjectName, place, day, hops + 1, from, false);
    }

    public Word saidAloud() {
        return new Word(player, deed, regard, subject, subjectName, place, day, hops, teller, true);
    }

    public boolean firstHand() {
        return hops == 0;
    }
}
