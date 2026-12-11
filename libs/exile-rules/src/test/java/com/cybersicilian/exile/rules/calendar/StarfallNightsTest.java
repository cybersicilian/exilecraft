package com.cybersicilian.exile.rules.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StarfallNightsTest {
    @Test
    void aboutOneNightAMonth() {
        int days = 168 * 50, hits = 0;
        for (long d = 0; d < days; d++) if (StarfallNights.rolled(2027L, d)) hits++;
        double perMonth = hits / (days / 14.0);
        assertTrue(perMonth > 0.8 && perMonth < 1.2, "nights a month: " + perMonth);
    }

    @Test
    void theSameSeedRollsTheSameNights() {
        for (long d = -200; d < 200; d++) assertEquals(StarfallNights.rolled(7L, d), StarfallNights.rolled(7L, d));
    }

    @Test
    void anotherSeedRollsOtherNights() {
        int differ = 0;
        for (long d = 0; d < 168; d++) if (StarfallNights.rolled(1L, d) != StarfallNights.rolled(2L, d)) differ++;
        assertNotEquals(0, differ);
    }

    @Test
    void noLongDroughtInAYear() {
        long last = -1, longest = 0;
        for (long d = 0; d < 168 * 20; d++) {
            if (!StarfallNights.rolled(2027L, d)) continue;
            if (last >= 0) longest = Math.max(longest, d - last);
            last = d;
        }
        assertTrue(longest < 168, "longest gap " + longest);
    }
}
