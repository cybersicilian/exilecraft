package com.cybersicilian.exile_core.company.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OfferQueueTest {
    @Test void latestWinsAndAcceptanceWaitsForConfirmation() {
        var q = new OfferQueue<String>();
        assertTrue(q.select(1, "axe"));
        assertFalse(q.select(2, "saw"));
        assertFalse(q.select(3, "ore"));
        assertEquals(3, q.selected(-1));
        assertEquals(3, q.reply(1, false, e -> e.snapshot().equals("ore")).slot());
        assertTrue(q.pending());
        assertNull(q.reply(3, false, e -> true));
        assertFalse(q.pending());
    }

    @Test void staleRetriesOnlyLiveEditsAndNeverRejectedOffers() {
        var q = new OfferQueue<String>();
        q.select(1, "axe");
        assertEquals(1, q.reply(-1, true, e -> true).slot());
        assertNull(q.reply(-1, false, e -> true));
        assertFalse(q.pending());
        q.select(1, "axe");
        q.select(2, "saw");
        assertNull(q.reply(1, true, e -> false));
        assertFalse(q.pending());
    }

    @Test void deselectAndReturningToConfirmedSlotAvoidRedundantOffers() {
        var q = new OfferQueue<String>();
        q.select(1, "axe");
        q.select(-1, "");
        assertEquals(-1, q.reply(1, false, e -> true).slot());
        q.select(3, "ore");
        q.select(-1, "");
        assertNull(q.reply(-1, false, e -> true));
        assertFalse(q.pending());
    }
}
