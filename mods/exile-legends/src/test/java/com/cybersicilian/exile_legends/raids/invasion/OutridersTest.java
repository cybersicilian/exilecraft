package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The outriders' three ends move the herald (#2185). */
class OutridersTest {
    @Test
    void reportsMakeTheHeraldLikelier() {
        assertEquals(0.12, Outriders.odds(0.12, 0), 1e-9);
        assertEquals(0.18, Outriders.odds(0.12, 1), 1e-9);
        assertEquals(0.30, Outriders.odds(0.12, Outriders.MAX_REPORTS + 5), 1e-9); // capped at three reports
        assertEquals(1.0, Outriders.odds(0.6, 3), 1e-9);
    }

    @Test
    void eachEndMovesTheTimer() {
        assertEquals(1, Outriders.reportsAfter(0, Outriders.Outcome.REPORTED));
        assertEquals(2, Outriders.reportsAfter(1, Outriders.Outcome.TAILED));
        assertEquals(Outriders.MAX_REPORTS, Outriders.reportsAfter(Outriders.MAX_REPORTS, Outriders.Outcome.REPORTED));
        assertEquals(0, Outriders.reportsAfter(0, Outriders.Outcome.SLAIN));
        assertEquals(1, Outriders.reportsAfter(2, Outriders.Outcome.SLAIN));
        assertEquals(10 + Outriders.SLAIN_DELAY_DAYS, Outriders.heldAfter(-1, 10, Outriders.Outcome.SLAIN));
        assertEquals(20, Outriders.heldAfter(20, 10, Outriders.Outcome.SLAIN)); // a longer hold stands
        assertEquals(-1, Outriders.heldAfter(-1, 10, Outriders.Outcome.REPORTED));
    }

    @Test
    void tailingNeedsMostOfTheWayHome() {
        assertTrue(Outriders.tailed(6, 10));
        assertFalse(Outriders.tailed(5, 10));
        assertFalse(Outriders.tailed(0, 0));
    }

    @Test
    void theHollowedSendThem() {
        assertTrue(Outriders.rider("exile_legends:hollowed_muster").isPresent());
        assertFalse(Outriders.rider("exile_legends:storm_night").isPresent());
    }
}
