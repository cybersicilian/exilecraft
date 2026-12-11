package com.cybersicilian.exile_legends.family;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Player-to-player marriage (#3356): both must offer, within the minute, and the tree's bars still hold. */
class RingOffersTest {
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

    @Test
    void bothMustOfferWithinTheMinute() {
        RingOffers offers = new RingOffers();
        assertEquals(RingOffers.Answer.OFFERED, offers.offer(a, b, 0));
        assertEquals(RingOffers.Answer.ACCEPTED, offers.offer(b, a, RingOffers.WINDOW_TICKS));
        assertEquals(RingOffers.Answer.OFFERED, offers.offer(a, b, 10), "an accepted pair's offers are spent");
    }

    @Test
    void aLateOrMisdirectedOfferIsOnlyAnOffer() {
        RingOffers offers = new RingOffers();
        offers.offer(a, b, 0);
        assertEquals(RingOffers.Answer.OFFERED, offers.offer(b, a, RingOffers.WINDOW_TICKS + 1), "too late");
        RingOffers other = new RingOffers();
        other.offer(a, c, 0);
        assertEquals(RingOffers.Answer.OFFERED, other.offer(b, a, 5), "a offered to c, not b");
        assertThrows(IllegalArgumentException.class, () -> other.offer(a, a, 0));
    }

    @Test
    void theTreeBarsTheMarriedAndKin() {
        FamilyTree tree = new FamilyTree();
        tree.member(a, "A", true);
        tree.member(b, "B", true);
        tree.member(c, "C", true);
        assertTrue(FamilyRules.refusesPlayers(a, b, tree).isEmpty());
        tree.marry(a, c);
        assertEquals(Optional.of("you_are_married"), FamilyRules.refusesPlayers(a, b, tree));
        assertEquals(Optional.of("taken"), FamilyRules.refusesPlayers(b, a, tree));
    }
}
