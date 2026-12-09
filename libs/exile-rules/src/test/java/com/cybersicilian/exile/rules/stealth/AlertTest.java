package com.cybersicilian.exile.rules.stealth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AlertTest {
    @Test
    void plainlySeenIsSpottedAtOnce() {
        assertTrue(Alert.spotted(Alert.next(0, Notice.SEEN, 0.05)));
    }

    @Test
    void aFaintNoticeBuildsOverSeconds() {
        double alert = 0;
        int halfSeconds = 0;
        while (!Alert.spotted(alert)) {
            alert = Alert.next(alert, 0.25, 0.5);
            halfSeconds++;
        }
        assertEquals(4, halfSeconds); // two seconds
        double a = Alert.next(0, 0.25, 0.5);
        assertTrue(Alert.suspicious(Alert.next(a, 0.25, 0.5)));
    }

    @Test
    void nothingNoticedDrainsAndTooFaintIsNothing() {
        assertEquals(0.75, Alert.next(1.0 - 1e-9, 0, 1), 1e-6);
        assertEquals(0.5 - Alert.DRAIN, Alert.next(0.5, Alert.FAINT / 2, 1), 1e-9);
        assertEquals(0, Alert.next(0.1, 0, 1), 1e-9);
    }

    @Test
    void aLongGapCountsAsOneSecond() {
        assertEquals(Alert.next(0, 0.2, 1), Alert.next(0, 0.2, 30), 1e-9);
    }

    @Test
    void aHunterGivesUpFiveSecondsAfterLastNoticing() {
        assertFalse(Alert.lost(100));
        assertTrue(Alert.lost(101));
    }
}
