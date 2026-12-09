package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A wand or staff's casting stats, from its three Tinkers parts (Noita's wand stats; docs/progression/spellcraft.md,
 * Vessels). The crystal sets capacity, draw and school; the shaft cast delay and spread; the binding recharge and
 * burn. Exile Tinkers reads each part's material stats into these records; the rules decide what the wand accepts and
 * what a cast costs.
 */
public final class Vessel {
    private Vessel() {}

    /**
     * The crystal's stats: slots, cards per cast, and the schools it takes (empty for a school-less crystal, which
     * takes every school). A Starglass crystal takes lightning and evocation, Act 1's two schools.
     */
    public record Crystal(int capacity, int draw, Set<School> schools) {
        public Crystal {
            if (capacity < 1 || draw < 1 || draw > capacity) throw new IllegalArgumentException("bad crystal");
            schools = schools.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(schools));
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

    /** A staff holds this many times its crystal's slots: the long deck in two hands. */
    public static final int STAFF_CAPACITY = 2;
    /** A staff casts this much slower than a wand of the same shaft. */
    public static final float STAFF_DELAY = 1.5f;

    /**
     * A vessel from its three parts: a wand takes them as they are; a staff holds {@link #STAFF_CAPACITY} times the
     * crystal's slots (the same draw) and waits {@link #STAFF_DELAY} times the shaft's delay between casts.
     */
    public static Stats assemble(Crystal crystal, Shaft shaft, Binding binding, boolean staff, boolean shuffle) {
        if (!staff) return new Stats(crystal, shaft, binding, false, shuffle);
        Crystal c = new Crystal(crystal.capacity() * STAFF_CAPACITY, crystal.draw(), crystal.schools());
        Shaft s = new Shaft(Math.round(shaft.castDelay() * STAFF_DELAY), shaft.spread());
        return new Stats(c, s, binding, true, shuffle);
    }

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
        Set<School> takes = wand.crystal().schools();
        if (card instanceof Card.Payload p && !hollowSeal && !takes.isEmpty()) {
            if (p.schools().stream().anyMatch(x -> !takes.contains(x))) return Optional.of(Refusal.WRONG_SCHOOL);
        }
        return Optional.empty();
    }

    /** The Resonance a payload costs from this wand: its own cost, times the binding's burn, rounded up. */
    public static int cost(Stats wand, int baseCost) {
        return burned(wand.binding().burn(), baseCost);
    }

    /** A cost at {@code burn}: the cost times the burn, rounded up (a burn of 1 changes nothing). */
    public static int burned(float burn, double baseCost) {
        return (int) Math.ceil(Math.max(0, baseCost) * burn - 1e-6);
    }

    /** The deck this wand plays, with the card fused into its crystal (if any). */
    public static Deck deck(Stats wand, List<Card> laid, Optional<Card.Payload> fused, long seed) {
        return Deck.of(laid, wand.crystal().draw(), fused, wand.shuffle(), seed);
    }

    /** Charged casts open at this Channeling level (docs/progression/spellcraft.md § 4). */
    /**
     * A found wand's cards (#2403): the highest Iron's rarity a card rolled into it may have in an act, banded as
     * Apotheosis' world tiers (Haven 0-1 common, Frontier 2-3 uncommon, Ascent 4-5 rare, Summit 6-8 epic, then legendary).
     */
    public static int foundRarity(int act) {
        if (act <= 1) return 0;
        if (act <= 3) return 1;
        if (act <= 5) return 2;
        return act <= 8 ? 3 : 4;
    }

    /** How many cards a found wand is rolled with: one, plus {@code roll} (any int) up to the crystal's capacity. */
    public static int foundCount(Stats wand, int roll) {
        int cap = Math.max(1, wand.crystal().capacity());
        return 1 + Math.floorMod(roll, cap);
    }

    public static final int CHARGE_FROM = 45;
    /** Channeling levels per further second of charge a staff can hold, and the most it ever holds. */
    public static final int CHARGE_STEP = 20, CHARGE_MOST = 3;

    /**
     * A staff's charge cap at a Channeling level (#2399): none before {@link #CHARGE_FROM}, one there, one more every
     * {@link #CHARGE_STEP} levels, at most {@link #CHARGE_MOST} (45: 1, 65: 2, 85 and up: 3).
     */
    public static int chargeCap(int channeling) {
        return channeling < CHARGE_FROM ? 0 : Math.min(CHARGE_MOST, 1 + (channeling - CHARGE_FROM) / CHARGE_STEP);
    }

    /** Seconds of charge a staff can store; each one is a free Empowered on the next card. Wands don't charge. */
    public static int chargeLevels(Stats wand, int ticksHeld, int chargeCap) {
        if (!wand.staff()) return 0;
        return Math.max(0, Math.min(chargeCap, ticksHeld / 20));
    }
}
