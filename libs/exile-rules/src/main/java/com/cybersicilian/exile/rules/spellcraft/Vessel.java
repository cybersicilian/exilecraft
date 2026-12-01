package com.cybersicilian.exile.rules.spellcraft;

import java.util.List;
import java.util.Optional;

/**
 * A wand or staff's casting stats, from its three Tinkers parts (Noita's wand stats; docs/progression/spellcraft.md,
 * Vessels). The crystal sets capacity, draw and school; the shaft cast delay and spread; the binding recharge and
 * burn. Exile Tinkers reads each part's material stats into these records; the rules decide what the wand accepts and
 * what a cast costs.
 */
public final class Vessel {
    private Vessel() {}

    /** The crystal's stats: slots, cards per cast, and its school (empty for a school-less crystal). */
    public record Crystal(int capacity, int draw, Optional<School> school) {
        public Crystal {
            if (capacity < 1 || draw < 1 || draw > capacity) throw new IllegalArgumentException("bad crystal");
        }
    }

    /** The shaft's stats: ticks between casts and the spread in degrees. */
    public record Shaft(int castDelay, float spread) {
        public Shaft {
            if (castDelay < 0 || spread < 0) throw new IllegalArgumentException("bad shaft");
        }
    }

    /** The binding's stats: ticks to recharge after the deck runs out, and the Resonance its cards cost as a fraction. */
    public record Binding(int recharge, float burn) {
        public Binding {
            if (recharge < 0 || burn <= 0) throw new IllegalArgumentException("bad binding");
        }
    }

    /** A whole wand. {@code staff}: two-handed, can charge. {@code shuffle}: an Unstable material in it. */
    public record Stats(Crystal crystal, Shaft shaft, Binding binding, boolean staff, boolean shuffle) {}

    /** Why a card can't go on a wand. */
    public enum Refusal { FULL, WRONG_SCHOOL, NOT_YET }

    /**
     * Whether {@code card} can be laid at the end of {@code laid}. A school crystal takes only cards whose words are
     * all its school or school-less ({@code hollowSeal} lifts that, the Act 10 accessory). Deck and logic cards open by act.
     */
    public static Optional<Refusal> accepts(Stats wand, List<Card> laid, Card card, int act, boolean hollowSeal) {
        if (laid.size() >= wand.crystal().capacity()) return Optional.of(Refusal.FULL);
        if (card instanceof DeckCard d && d.openAct() > act) return Optional.of(Refusal.NOT_YET);
        if (card instanceof LogicCard l && l.openAct() > act) return Optional.of(Refusal.NOT_YET);
        if (card instanceof Card.Payload p && !hollowSeal && wand.crystal().school().isPresent()) {
            School s = wand.crystal().school().get();
            if (p.schools().stream().anyMatch(x -> x != s)) return Optional.of(Refusal.WRONG_SCHOOL);
        }
        return Optional.empty();
    }

    /** The Resonance a payload costs from this wand: its own cost, times the binding's burn, rounded up. */
    public static int cost(Stats wand, int baseCost) {
        return (int) Math.ceil(Math.max(0, baseCost) * wand.binding().burn());
    }

    /** The deck this wand plays, with the card fused into its crystal (if any). */
    public static Deck deck(Stats wand, List<Card> laid, Optional<Card.Payload> fused, long seed) {
        return Deck.of(laid, wand.crystal().draw(), fused, wand.shuffle(), seed);
    }

    /** Seconds of charge a staff can store; each one is a free Empowered on the next card. Wands don't charge. */
    public static int chargeLevels(Stats wand, int ticksHeld, int chargeCap) {
        if (!wand.staff()) return 0;
        return Math.max(0, Math.min(chargeCap, ticksHeld / 20));
    }
}
