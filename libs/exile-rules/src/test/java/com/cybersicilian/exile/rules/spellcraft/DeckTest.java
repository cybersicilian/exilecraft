package com.cybersicilian.exile.rules.spellcraft;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DeckTest {
    static final Card.Sentence FROST = new Card.Sentence(1, 0, Set.of(School.ICE));
    static final Card.Sentence FLARE = new Card.Sentence(2, 2, Set.of(School.FIRE));
    static final Card.Named BOLT = new Card.Named("irons_spellbooks:firebolt", School.FIRE, 0, false);

    static Shot only(Deck.Cast c) {
        return c.shot().orElseThrow();
    }

    @Test
    void aPalmedCardWaitsForAnotherCastEvenWithFusion() {
        Deck d = Deck.of(List.of(FROST, FLARE, BOLT),1,Optional.empty(),false,0);
        Deck.Cast first = d.cast(0,2);
        assertEquals(new Shot.Together(List.of(new Shot.Leaf(FLARE),new Shot.Leaf(BOLT)),false),only(first));
        Deck.Cast last = first.after().cast(0,2);
        assertEquals(new Shot.Leaf(FROST),only(last));
        assertTrue(last.recharge());
        assertEquals(new Shot.Leaf(FROST),only(last.after().cast()));
    }

    @Test
    void deckPreviewAndDrawUseTheSameDeferredSlotAcrossShuffles() {
        var cards = List.<Card>of(FROST,FLARE,BOLT);
        for (int seed=0;seed<32;seed++) {
            var order = Deck.ordered(cards,true,seed,2,1);
            Deck d = Deck.of(cards,1,Optional.empty(),true,seed).at(1,2);
            Deck.Cast a=d.cast(1,1);
            assertEquals(new Shot.Leaf((Card.Payload)order.get(1)),only(a));
            assertEquals(new Shot.Leaf((Card.Payload)order.get(2)),only(a.after().cast(1,1)));
        }
    }

    @Test
    void playsInOrderAndRechargesAtTheEnd() {
        Deck d = Deck.of(List.of(FROST, FLARE), 1, Optional.empty(), false, 0);
        Deck.Cast first = d.cast();
        assertEquals(new Shot.Leaf(FROST), only(first));
        assertFalse(first.recharge());
        Deck.Cast second = first.after().cast();
        assertEquals(new Shot.Leaf(FLARE), only(second));
        assertTrue(second.recharge());
        assertEquals(0, second.after().cursor());
        assertEquals(1, second.after().cycle());
    }

    @Test
    void drawTakesSeveralUnitsAtOnce() {
        Deck.Cast c = Deck.of(List.of(FROST, FLARE, BOLT), 2, Optional.empty(), false, 0).cast();
        assertEquals(new Shot.Together(List.of(new Shot.Leaf(FROST), new Shot.Leaf(FLARE)), false), only(c));
        assertEquals(2, c.after().cursor());
    }

    @Test
    void twinCastsTheNextTwoTogetherAndRaisesTheCircle() {
        Deck.Cast c = Deck.of(List.of(DeckCard.TWIN, FROST, FLARE), 1, Optional.empty(), false, 0).cast();
        Shot s = only(c);
        assertEquals(new Shot.Together(List.of(new Shot.Leaf(FROST), new Shot.Leaf(FLARE)), true), s);
        assertEquals(FLARE.circle() + 1, Circles.ofShot(s));
        assertTrue(c.recharge());
    }

    @Test
    void triggerFiresTheSecondFromTheFirstsHit() {
        Shot s = only(Deck.of(List.of(DeckCard.TRIGGER, BOLT, FROST), 1, Optional.empty(), false, 0).cast());
        assertEquals(new Shot.Follow(new Shot.Leaf(BOLT), Shot.When.ON_HIT, new Shot.Leaf(FROST)), s);
    }

    @Test
    void deckCardsNest() {
        // Trigger: a twin bolt pair, then on hit an expiring frost that bursts into flare
        List<Card> cards = List.of(DeckCard.TRIGGER, DeckCard.TWIN, BOLT, BOLT, DeckCard.EXPIRY, FROST, FLARE);
        Shot s = only(Deck.of(cards, 1, Optional.empty(), false, 0).cast());
        Shot.Follow f = assertInstanceOf(Shot.Follow.class, s);
        assertInstanceOf(Shot.Together.class, f.carrier());
        Shot.Follow inner = assertInstanceOf(Shot.Follow.class, f.then());
        assertEquals(Shot.When.ON_END, inner.when());
        assertEquals(3, s.raisers());
        assertEquals(List.of(BOLT, BOLT, FROST, FLARE), s.payloads());
    }

    @Test
    void aDeckCardAtTheEndWrapsToTheTopOnceAndRecharges() {
        Deck.Cast first = Deck.of(List.of(FROST, DeckCard.TWIN), 1, Optional.empty(), false, 0).cast();
        Deck.Cast c = first.after().cast();
        // Twin at the end takes what it can after wrapping: FROST, then nothing more (no second wrap)
        assertEquals(new Shot.Leaf(FROST), only(c));
        assertTrue(c.recharge());
    }

    @Test
    void echoesCopyTheFirstAndLastPayload() {
        List<Card> cards = List.of(FROST, DeckCard.ECHO, DeckCard.LAST_ECHO, FLARE);
        Deck d = Deck.of(cards, 4, Optional.empty(), false, 0);
        Shot s = only(d.cast());
        assertEquals(List.of(FROST, FROST, FLARE, FLARE), s.payloads());
    }

    @Test
    void divideAndFanWrapTheNextUnit() {
        Shot s = only(Deck.of(List.of(DeckCard.DIVIDE, DeckCard.FAN, FROST), 1, Optional.empty(), false, 0).cast());
        assertEquals(new Shot.Divided(3, new Shot.Fanned(new Shot.Leaf(FROST))), s);
        assertEquals(FROST.circle(), Circles.ofShot(s));
    }

    @Test
    void theFusedCardGoesWithEveryCastForFree() {
        Card.Named fused = new Card.Named("irons_spellbooks:spark", School.LIGHTNING, 0, false);
        Deck d = Deck.of(List.of(FROST, FLARE), 1, Optional.of(fused), false, 0);
        Shot s = only(d.cast());
        assertEquals(new Shot.Together(List.of(new Shot.Leaf(FROST), new Shot.Leaf(fused)), false), s);
        assertEquals(0, s.raisers());
        assertEquals(new Shot.Leaf(fused), only(Deck.of(List.of(), 1, Optional.of(fused), false, 0).cast()));
    }

    @Test
    void anEmptyDeckCastsNothing() {
        Deck.Cast c = Deck.of(List.of(), 1, Optional.empty(), false, 0).cast();
        assertTrue(c.shot().isEmpty());
        assertTrue(c.recharge());
    }

    @Test
    void anUnstableWandShufflesEachTimeRoundButTheSeedFixesIt() {
        List<Card> cards = List.of(FROST, FLARE, BOLT, new Card.Flask());
        Deck a = Deck.of(cards, 1, Optional.empty(), true, 42);
        Deck b = Deck.of(cards, 1, Optional.empty(), true, 42);
        assertEquals(a.order(), b.order());
        assertEquals(new HashSet<>(cards), new HashSet<>(a.order()));
        Set<List<Card>> seen = new HashSet<>();
        for (int cycle = 0; cycle < 12; cycle++) seen.add(a.at(0, cycle).order());
        assertTrue(seen.size() > 1, "the order changes between cycles");
        assertEquals(cards, Deck.of(cards, 1, Optional.empty(), false, 42).order());
    }

    @Test
    void storedCursorResumes() {
        Deck d = Deck.of(List.of(FROST, FLARE, BOLT), 1, Optional.empty(), false, 0).at(2, 5);
        Deck.Cast c = d.cast();
        assertEquals(new Shot.Leaf(BOLT), only(c));
        assertEquals(6, c.after().cycle());
    }
}
