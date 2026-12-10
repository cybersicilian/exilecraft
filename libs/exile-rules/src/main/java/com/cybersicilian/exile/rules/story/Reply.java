package com.cybersicilian.exile.rules.story;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One answer to an event (docs/exile-ai.md § Events): a line at the foot of a letter, a talk option, a way to meet a
 * strike. Picking it is the choice. A reply with a {@code road} sends the player to do it; one without is done on the
 * page or, for townsfolk, by hand in the town. Its {@code deeds} and {@code terms} land as an ending's do, and
 * {@code prices} are what it says it costs, from the ledger, before it is picked.
 *
 * @param opens the questline it opens, if it does (§ Questlines from events)
 */
public record Reply(String key, Does does, Optional<Objective> road, List<Deed> deeds, List<Reward> terms,
                    List<Price> prices, Optional<Opens> opens) {
    public Reply {
        deeds = List.copyOf(deeds);
        terms = List.copyOf(terms);
        prices = List.copyOf(prices);
    }

    /** What the player does, by a verb the pack has. An event's replies each do a different thing. */
    public enum Does {
        /** Post a guard, and be there. */
        GUARD,
        /** Meet a plotter or a slanderer face to face. */
        CONFRONT,
        /** Carry proof to someone who will judge it. */
        EXPOSE,
        /** Be elsewhere: an empty bed, another road. */
        FLEE,
        /** Coin or goods, so it ends. */
        PAY,
        GO, SEND, ATTEND, TAKE, REFUSE, DECLINE,
        /** Take someone in. */
        SHELTER,
        /** Back a claim, or speak for someone. */
        BACK,
        /** Have a tithe remitted. */
        REMIT,
        MEDIATE, SIDE, CURE, LAY_TO_REST,
        /** Steel: a duel answered, blades met. */
        FIGHT,
        SELL;

        /** Those whom it was done for remember it kindly. */
        private static final EnumSet<Does> KIND = EnumSet.of(GO, SEND, ATTEND, SHELTER, BACK, MEDIATE, CURE,
                LAY_TO_REST);
        /** Answers to a sign that end the scheme; the others only make ready for it. */
        private static final EnumSet<Does> ENDS = EnumSet.of(CONFRONT, EXPOSE, PAY);

        public boolean kind() { return KIND.contains(this); }

        public boolean ends() { return ENDS.contains(this); }
    }

    /** A questline the director opens from it: the lead of that subject where the ledger offers one. */
    public record Opens(Archetype archetype, String subject) {
    }

    /** What a reply says it costs. */
    public sealed interface Price {
        /** A house will take it as a wrong. */
        record Wrongs(Ref.HouseRef house) implements Price {
        }

        /** A townsperson will. */
        record Slights(UUID who) implements Price {
        }

        /** It takes something of the player's. */
        record Gives(Objective.Carry what, Ref to) implements Price {
        }

        /** Someone may come for them over it. */
        record Risks(Ref.PersonRef from) implements Price {
        }
    }
}
