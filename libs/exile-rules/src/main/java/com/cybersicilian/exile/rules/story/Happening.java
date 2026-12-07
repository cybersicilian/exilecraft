package com.cybersicilian.exile.rules.story;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * An event (docs/exile-ai.md § Events): a small thing that happened, with one choice. It cites the facts it rests on,
 * casts people of the ledger and asks the player something by verbs the pack has.
 *
 * @param folk   the townsfolk it touches: each keeps a memory of it (Legends)
 * @param town   where it must be met; empty when it finds the player anywhere, as a letter does
 * @param scheme the design behind a sign or a strike
 * @param replies two or three; the last is what silence says ({@link #silence})
 */
public record Happening(String id, Kind kind, List<Fact> facts, List<Cast> cast, List<UUID> folk,
                        Optional<Ref.TownRef> town, Optional<Scheme> scheme, int weight, List<Reply> replies) {
    public Happening {
        facts = List.copyOf(facts);
        cast = List.copyOf(cast);
        folk = List.copyOf(folk);
        replies = List.copyOf(replies);
    }

    /** Where events come from (§ Events' table). */
    public enum From { RIVAL, FRIEND, DEATH, SECRET, TOWNSFOLK, GATHERING, DEED }

    /** How one reaches the player (Ian's card): never by a window. */
    public enum Delivery { LETTER, VISITOR, TALK, SCENE }

    /** The catalogue. Scenes on the road are #1699's. */
    public enum Kind {
        /** Standing falls where it is heard. */
        SLANDER(From.RIVAL, Tone.TROUBLE, Delivery.TALK),
        /** A bid against the player's title. */
        BID(From.RIVAL, Tone.TROUBLE, Delivery.LETTER),
        /** A duel asked for: by a rival, or by one who knows the player's name. */
        CHALLENGE(From.RIVAL, Tone.TROUBLE, Delivery.VISITOR),
        /** The sign before a strike: a friend's warning, a rumour, a watcher, a taster taken ill. */
        SIGN(From.RIVAL, Tone.THREAT, Delivery.LETTER),
        /** Blades on the road, poison at a feast, a knife in the night, a thief's hand. */
        STRIKE(From.RIVAL, Tone.THREAT, Delivery.SCENE),
        GIFT(From.FRIEND, Tone.KINDNESS, Delivery.VISITOR),
        ASK(From.FRIEND, Tone.NEWS, Delivery.LETTER),
        WILL(From.DEATH, Tone.KINDNESS, Delivery.LETTER),
        FUNERAL(From.DEATH, Tone.NEWS, Delivery.LETTER),
        ORPHAN(From.DEATH, Tone.NEWS, Delivery.VISITOR),
        WIDOW(From.DEATH, Tone.NEWS, Delivery.LETTER),
        LEVERAGE(From.SECRET, Tone.NEWS, Delivery.TALK),
        QUARREL(From.TOWNSFOLK, Tone.TROUBLE, Delivery.TALK),
        COURTSHIP(From.TOWNSFOLK, Tone.KINDNESS, Delivery.TALK),
        AMBITION(From.TOWNSFOLK, Tone.NEWS, Delivery.TALK),
        SICKNESS(From.TOWNSFOLK, Tone.TROUBLE, Delivery.TALK),
        HAUNTING(From.TOWNSFOLK, Tone.TROUBLE, Delivery.TALK),
        /** Someone walked out and left a letter (#1720). */
        PARTING(From.TOWNSFOLK, Tone.NEWS, Delivery.LETTER),
        FEAST(From.GATHERING, Tone.KINDNESS, Delivery.LETTER),
        COURT_DAY(From.GATHERING, Tone.NEWS, Delivery.LETTER),
        WEDDING(From.GATHERING, Tone.KINDNESS, Delivery.LETTER),
        /** The kin of someone the player killed ask a price for them. */
        WEREGILD(From.DEED, Tone.TROUBLE, Delivery.LETTER),
        SONG(From.DEED, Tone.KINDNESS, Delivery.TALK),
        SUMMONS(From.DEED, Tone.NEWS, Delivery.LETTER),
        FENCE(From.DEED, Tone.NEWS, Delivery.VISITOR);

        private final From from;
        private final Tone tone;
        private final Delivery delivery;

        Kind(From from, Tone tone, Delivery delivery) {
            this.from = from;
            this.tone = tone;
            this.delivery = delivery;
        }

        public From from() { return from; }

        public Tone tone() { return tone; }

        public Delivery delivery() { return delivery; }

        /** Loud: a quiet day follows it. */
        public boolean loud() { return tone == Tone.TROUBLE || tone == Tone.THREAT; }
    }

    public Optional<Ref> role(Role r) {
        return cast.stream().filter(c -> c.role() == r).map(Cast::ref).findFirst();
    }

    /** What the town's tension counts when it comes: a sign or a strike is a plot's, once for both. */
    public Optional<Blow> blow() {
        return scheme.isPresent() ? Optional.of(Blow.PLOT) : Optional.empty();
    }

    /** The reply no answer stands for; none for a sign or a strike, which come as they will. */
    public Optional<Reply> silence() {
        return scheme.isPresent() ? Optional.empty() : Optional.of(replies.get(replies.size() - 1));
    }
}
