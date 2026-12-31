package com.cybersicilian.exile.rules.spellcraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * The cards laid along a wand, played Noita-style (docs/progression/spellcraft.md, Cards and decks). Each cast draws
 * {@code draw} units in order; a deck card pulls in the units it needs. When the last card has been played the wand
 * must recharge before starting again from the top, and a deck card at the end wraps round to the top for what it
 * needs (once per cast). An unstable wand plays its cards in a shuffled order, a new shuffle each time round.
 *
 * <p>A deck is a value: {@link #cast} returns the shot and the deck as it stands afterwards. Exile Core stores the
 * cursor and cycle on the wand; the cards stay on the wand's slots.
 */
public final class Deck {
    private final List<Card> cards;
    private final int draw;
    private final Optional<Card.Payload> fused;
    private final boolean shuffle;
    private final long seed;
    private final int cursor;
    private final int cycle;

    private Deck(List<Card> cards, int draw, Optional<Card.Payload> fused, boolean shuffle, long seed, int cursor, int cycle) {
        if (draw < 1) throw new IllegalArgumentException("a wand draws at least one card");
        this.cards = List.copyOf(cards);
        this.draw = draw;
        this.fused = fused;
        this.shuffle = shuffle;
        this.seed = seed;
        this.cursor = cursor;
        this.cycle = cycle;
    }

    /** A deck at its top. {@code fused}: the card grown into the crystal, added to every cast. */
    public static Deck of(List<Card> cards, int draw, Optional<Card.Payload> fused, boolean shuffle, long seed) {
        return new Deck(cards, draw, fused, shuffle, seed, 0, 0);
    }

    /** A deck part-way through, as Exile Core stored it on the wand. */
    public Deck at(int cursor, int cycle) {
        return new Deck(cards, draw, fused, shuffle, seed, Math.floorMod(cursor, Math.max(cards.size(), 1)), cycle);
    }

    public int cursor() { return cursor; }

    public int cycle() { return cycle; }

    /** The result of one cast: what goes off (empty if nothing could), whether the wand now recharges, the deck after. */
    public record Cast(Optional<Shot> shot, boolean recharge, Deck after) {}

    /** Play one cast from the cursor. */
    public Cast cast() {
        return cast(-1,1);
    }

    /** Defer one slot in this cycle and optionally draw successive units into the same cast.
     * A deferred card is reserved for a later cast even when several top-level units are drawn. */
    public Cast cast(int deferred, int minimumDraw) {
        Reader r = new Reader(deferred < 0 ? order() : ordered(cards,shuffle,seed,cycle,deferred));
        List<Shot> shots = new ArrayList<>();
        for (int i = 0; i < Math.max(draw, minimumDraw) && r.hasNext() && !r.wrapped; i++) {
            if (deferred >= 0 && i > 0 && r.pos == cards.size()-1) break;
            r.unit().ifPresent(shots::add);
        }
        fused.ifPresent(f -> shots.add(new Shot.Leaf(f)));
        boolean recharge = r.pos >= cards.size() || r.wrapped || cards.isEmpty();
        Deck after = recharge ? new Deck(cards, draw, fused, shuffle, seed, 0, cycle + 1)
                              : new Deck(cards, draw, fused, shuffle, seed, r.pos, cycle);
        Optional<Shot> shot = shots.isEmpty() ? Optional.empty()
                : Optional.of(shots.size() == 1 ? shots.get(0) : new Shot.Together(shots, false));
        return new Cast(shot, recharge, after);
    }

    /** The cards in the order this time round: as laid, or shuffled by the seed and the cycle. */
    List<Card> order() {
        return ordered(cards,shuffle,seed,cycle,-1);
    }

    /** Same permutation for rule cards and their inventory preview. No mutation of the stored slots. */
    public static <T> List<T> ordered(List<T> laid, boolean shuffle, long seed, int cycle, int deferred) {
        if (!shuffle && deferred < 0) return laid;
        List<T> out = new ArrayList<>(laid);
        if (shuffle) Collections.shuffle(out, new Random(seed * 31 + cycle));
        if (deferred >= 0 && deferred < out.size()-1) out.add(out.remove(deferred));
        return out;
    }

    /** Reads units from the ordered cards, starting at the cursor, wrapping at most once. */
    private final class Reader {
        final List<Card> seq;
        int pos = cursor;
        boolean wrapped;

        Reader(List<Card> seq) { this.seq = seq; }

        boolean hasNext() { return pos < seq.size(); }

        /** The next card, wrapping to the top once if a deck card needs more; empty when there's none left. */
        Optional<Card> next(boolean mayWrap) {
            if (pos >= seq.size()) {
                if (!mayWrap || wrapped || seq.isEmpty()) return Optional.empty();
                wrapped = true;
                pos = 0;
            }
            return Optional.of(seq.get(pos++));
        }

        Optional<Shot> unit() { return unit(false); }

        Optional<Shot> unit(boolean inner) {
            Optional<Card> c = next(inner);
            if (c.isEmpty()) return Optional.empty();
            return switch (c.get()) {
                case Card.Payload p -> Optional.of(new Shot.Leaf(p));
                case DeckCard d -> deck(d);
                case LogicCard l -> logic(l);
            };
        }

        private Optional<Shot> deck(DeckCard d) {
            return switch (d) {
                case ECHO -> payloadAt(true).map(Shot.Leaf::new);
                case LAST_ECHO -> payloadAt(false).map(Shot.Leaf::new);
                case TWIN, TRIPLE -> {
                    List<Shot> group = new ArrayList<>();
                    for (int i = 0; i < d.takes(); i++) unit(true).ifPresent(group::add);
                    yield group.isEmpty() ? Optional.empty()
                            : Optional.of(group.size() == 1 ? group.get(0) : new Shot.Together(group, true));
                }
                case TRIGGER, TIMER, EXPIRY -> {
                    Optional<Shot> carrier = unit(true);
                    Optional<Shot> then = unit(true);
                    if (carrier.isEmpty()) yield Optional.empty();
                    if (then.isEmpty()) yield carrier;
                    Shot.When when = d == DeckCard.TRIGGER ? Shot.When.ON_HIT
                            : d == DeckCard.TIMER ? Shot.When.AFTER_BEAT : Shot.When.ON_END;
                    yield Optional.of(new Shot.Follow(carrier.get(), when, then.get()));
                }
                case FAN -> unit(true).map(Shot.Fanned::new);
                case DIVIDE -> unit(true).map(s -> new Shot.Divided(3, s));
            };
        }

        private Optional<Shot> logic(LogicCard l) {
            return switch (l.kind()) {
                case BRANCH -> {
                    Optional<Shot> then = unit(true);
                    Optional<Shot> otherwise = unit(true);
                    yield then.map(t -> new Shot.Branch(l, t, otherwise));
                }
                case WHEN -> unit(true).map(t -> new Shot.Branch(l, t, Optional.empty()));
                case SEEK -> unit(true).map(t -> new Shot.Seek(l, t));
                case REPEAT -> unit(true).map(t -> new Shot.Repeat(l, t));
            };
        }

        /** The deck's first (or last) payload as laid, which the echoes copy. */
        private Optional<Card.Payload> payloadAt(boolean first) {
            for (int i = 0; i < cards.size(); i++) {
                Card c = cards.get(first ? i : cards.size() - 1 - i);
                if (c instanceof Card.Payload p) return Optional.of(p);
            }
            return Optional.empty();
        }
    }
}
