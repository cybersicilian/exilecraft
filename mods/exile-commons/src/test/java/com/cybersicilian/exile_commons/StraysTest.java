package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Strays;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Town pets (#1181): a stray comes to a fed town with a bed, one at a time, and not again for a week. */
class StraysTest {
    @Test
    void aStrayNeedsABedAFedTownAndNoPet() {
        assertTrue(Strays.movesIn(true, true, false, null, 5));
        assertFalse(Strays.movesIn(false, true, false, null, 5), "no bed");
        assertFalse(Strays.movesIn(true, false, false, null, 5), "a hungry town");
        assertFalse(Strays.movesIn(true, true, true, null, 5), "one pet at a time");
        assertFalse(Strays.movesIn(true, true, false, 5L, 5 + Strays.REST_DAYS - 1), "too soon after the last");
        assertTrue(Strays.movesIn(true, true, false, 5L, 5 + Strays.REST_DAYS));
    }

    @Test
    void itsComingLiftsCommunity() {
        Settlement s = new Settlement(UUID.randomUUID(), "Pet Test", 0);
        s.community = 98;
        Strays.lift(s);
        assertEquals(100, s.community);
    }
}
