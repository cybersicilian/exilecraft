package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.CampRows.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class CampRowsTest {
    @Test void noKitHasOneInvitationAndNoSpuriousWorkOrders() {
        var rows = choose(true, false, true, false);
        assertEquals(List.of(ARRIVALS, YARD, WOODLOT, PIT, FIELD, LODGE, CROFT, SHOP, WORKS, BUILDERS), rows);
        assertEquals(INVITATION, choose(true, false, true, true).get(1));
    }

    @Test void crewControlsAppearAfterSettleAndExtraBunksUnlockThePaidOption() {
        var rows = choose(false, true, true, false);
        assertEquals(ARRIVALS, rows.getFirst());
        assertFalse(rows.contains(INVITATION));
        assertTrue(rows.containsAll(List.of(GATHERING, CREW, GROWTH, WATCH)));
        assertEquals(INVITATION, choose(false, true, true, true).get(1));
        var full = choose(false, true, false, false);
        assertFalse(full.contains(ARRIVALS));
        assertEquals(INVITATION, full.getFirst());
    }

    @Test void establishedTownsKeepHousingAndWorkTools() {
        var rows = choose(false, false, true, false);
        assertEquals(INVITATION, rows.getFirst());
        assertTrue(rows.containsAll(List.of(LODGE, SHOP, YARD, BUILDERS, WORKS)));
        assertFalse(rows.contains(ARRIVALS));
        assertFalse(rows.contains(GATHERING));
    }

    @Test void noRowOrResidentSlotIsDuplicated() {
        for (int flags = 0; flags < 16; flags++) {
            var rows = choose((flags & 1) > 0, (flags & 2) > 0, (flags & 4) > 0, (flags & 8) > 0);
            assertEquals(rows.size(), rows.stream().distinct().count());
            assertFalse(rows.contains(PERSON));
            assertThrows(UnsupportedOperationException.class, () -> rows.add(PERSON));
        }
    }
}
