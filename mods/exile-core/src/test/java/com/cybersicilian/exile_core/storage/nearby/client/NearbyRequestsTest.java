package com.cybersicilian.exile_core.storage.nearby.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class NearbyRequestsTest {
    @Test void oneLookPerOpenWithFallbacks() {
        var r = new NearbyRequests();
        r.prefetched(100);
        assertFalse(r.needsLook(240, true));
        for (int i = 1; i < 40; i++) assertFalse(r.refreshDue());
        assertTrue(r.refreshDue());
        assertTrue(r.needsLook(300, true));
        r.prefetched(400);
        assertTrue(r.needsLook(500, false));
        r.prefetched(700);
        assertTrue(r.needsLook(2700, true));
    }

    @Test void typingAcrossRefreshRunsOnlyFinalSearch() {
        var r = new NearbyRequests();
        for (int i = 0; i < 6; i++) {
            r.edited(false);
            assertFalse(r.findDue(i == 3));
        }
        assertFalse(r.findDue(false));
        assertTrue(r.findDue(false));
        assertFalse(r.findDue(false));
        assertTrue(r.findDue(true));
        assertFalse(r.flush());
    }

    @Test void closingFlushesOnceAndClearingCancels() {
        var r = new NearbyRequests();
        r.edited(false);
        assertTrue(r.flush());
        assertFalse(r.flush());
        r.edited(false);
        r.edited(true);
        assertFalse(r.flush());
    }
}
