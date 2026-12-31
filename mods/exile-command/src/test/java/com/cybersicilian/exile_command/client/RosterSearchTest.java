package com.cybersicilian.exile_command.client;

import java.util.HashSet;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RosterSearchTest {
    @Test void everyStartingPageAndTargetIncludingDepartures() {
        for (int count : new int[] {1, 47, 48, 49, 96, 97, 350, 1025}) {
            int total = Math.ceilDiv(count, 48);
            for (int start = 0; start < total; start++) for (int target = -1; target < total; target++) {
                var seen = new HashSet<Integer>();
                var search = new RosterSearch();
                int page = start;
                while (true) {
                    assertTrue(page >= 0 && page < total && seen.add(page));
                    var next = search.after(page, count, 48, page == target);
                    if (next.isEmpty()) break;
                    assertNotEquals(page, target);
                    page = next.getAsInt();
                }
                if (target < 0) assertEquals(total, seen.size());
                else assertEquals(target, page);
                assertTrue(search.after(start, count, 48, false).isEmpty());
            }
        }
    }

    @Test void addingResidentsCannotExtendAnUnsuccessfulSearch() {
        var search = new RosterSearch();
        assertEquals(OptionalInt.of(0), search.after(1, 49, 48, false));
        assertTrue(search.after(0, 48000, 48, false).isEmpty());
    }

    @Test void clampedOrRepeatedPagesEndTheSearch() {
        var search = new RosterSearch();
        assertEquals(OptionalInt.of(1), search.after(0, 157, 48, false));
        assertTrue(search.after(0, 9, 48, false).isEmpty());
        assertTrue(new RosterSearch().after(0, 0, 48, false).isEmpty());
        assertTrue(new RosterSearch().after(0, 1, 0, false).isEmpty());
    }
}
