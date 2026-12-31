package com.cybersicilian.exile.rules.spellcraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What one cast of a deck sends out: a tree the deck runtime in Exile Core walks, handing each {@link Leaf} to Ars'
 * resolver or Iron's cast call with the right origin. Built by {@link Deck#cast}.
 */
public sealed interface Shot permits Shot.Leaf, Shot.Together, Shot.Fanned, Shot.Follow, Shot.Divided,
        Shot.Branch, Shot.Seek, Shot.Repeat {

    /** One payload going off from the current origin. */
    record Leaf(Card.Payload card) implements Shot {}

    /**
     * Several shots going off at once: a Twin or Triple cast ({@code multicast}), or a cast with the wand's fused card
     * beside it (not a multicast: the fused card is free).
     */
    record Together(List<Shot> shots, boolean multicast) implements Shot {
        public Together { shots = List.copyOf(shots); }
    }

    /** A shot whose spells spread in a fan. */
    record Fanned(Shot shot) implements Shot {}

    /** {@code then} goes off from {@code carrier}'s spell: where it hits, after a beat, or where it ends. */
    record Follow(Shot carrier, When when, Shot then) implements Shot {}

    /** A shot that goes off {@code times} times, each at {@code 1/times} of its strength. */
    record Divided(int times, Shot shot) implements Shot {}

    /** {@code then} if the subject passes {@code card}'s check, else {@code otherwise} (nothing, if absent). */
    record Branch(LogicCard card, Shot then, Optional<Shot> otherwise) implements Shot {}

    /** {@code then}, from the nearest thing that passes {@code card}'s check, aimed at it; fizzles if none. */
    record Seek(LogicCard card, Shot then) implements Shot {}

    /** {@code shot}, then again each beat while its subject passes {@code card}'s check, up to the card's count. */
    record Repeat(LogicCard card, Shot shot) implements Shot {}

    /** When a {@link Follow}'s second shot goes off. */
    enum When { ON_HIT, AFTER_BEAT, ON_END }

    /** Every payload in this shot, in order, counting a divided shot's payloads once. */
    default List<Card.Payload> payloads() {
        List<Card.Payload> out = new ArrayList<>();
        collect(this, out);
        return out;
    }

    /**
     * How many circles the deck cards that shaped this shot add: one each for Twin, Triple, Trigger, Timer, Expiry,
     * Branch (including When) and Seek; a Repeat adds one more per repetition past its second ({@link LogicCard#raises}).
     */
    default int raisers() {
        return switch (this) {
            case Leaf l -> 0;
            case Together t -> t.shots().stream().mapToInt(Shot::raisers).sum() + (t.multicast() ? 1 : 0);
            case Fanned f -> f.shot().raisers();
            case Follow f -> 1 + f.carrier().raisers() + f.then().raisers();
            case Divided d -> d.shot().raisers();
            case Branch b -> b.card().raises() + b.then().raisers() + b.otherwise().map(Shot::raisers).orElse(0);
            case Seek k -> k.card().raises() + k.then().raisers();
            case Repeat r -> r.card().raises() + r.shot().raisers();
        };
    }

    private static void collect(Shot s, List<Card.Payload> out) {
        switch (s) {
            case Leaf l -> out.add(l.card());
            case Together t -> t.shots().forEach(x -> collect(x, out));
            case Fanned f -> collect(f.shot(), out);
            case Follow f -> { collect(f.carrier(), out); collect(f.then(), out); }
            case Divided d -> collect(d.shot(), out);
            case Branch b -> { collect(b.then(), out); b.otherwise().ifPresent(x -> collect(x, out)); }
            case Seek k -> collect(k.then(), out);
            case Repeat r -> collect(r.shot(), out);
        }
    }
}
