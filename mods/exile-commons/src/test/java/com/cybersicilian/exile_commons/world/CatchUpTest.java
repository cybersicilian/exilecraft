package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The link's catch-up (#2364): forward to the database's clock, never back. */
class CatchUpTest {
    /** Ticks in a real minute at 20 a second. */
    private static final long MINUTE = 1_200L;

    @Test
    void aServerOffForMinutesComesBackThatManyMinutesOn() {
        long saved = 5_138_000L;
        for (long minutes : new long[] {1, 30, 60 * 8}) {
            assertEquals(saved + minutes * MINUTE, CatchUp.dayTime(saved, saved + minutes * MINUTE));
        }
    }

    @Test
    void aDatabaseBehindTheGameNeverMovesTimeBack() {
        assertEquals(5_138_000L, CatchUp.dayTime(5_138_000L, 5_000_000L), "an older copy of the database");
        assertEquals(5_138_000L, CatchUp.dayTime(5_138_000L, 0L), "a database that knows no time yet");
        assertEquals(5_138_000L, CatchUp.dayTime(5_138_000L, -1L), "nonsense from the wire");
    }

    @Test
    void inStepIsLeftAlone() {
        assertEquals(24_000L, CatchUp.dayTime(24_000L, 24_000L));
    }
}
