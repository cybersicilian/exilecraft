package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AimSpreadTest {
    @Test
    void aNoviceWandersMostAndAnAdeptNotAtAll() {
        assertEquals(AimSpread.NOVICE, AimSpread.degrees(1), 1e-9);
        assertEquals(AimSpread.NOVICE, AimSpread.degrees(0), 1e-9);
        assertEquals(0, AimSpread.degrees(AimSpread.STEADY), 1e-9);
        assertEquals(0, AimSpread.degrees(99), 1e-9);
    }

    @Test
    void theSpreadOnlyShrinksAndShrinksFastestEarly() {
        for (int l = 1; l < AimSpread.STEADY; l++) assertTrue(AimSpread.degrees(l + 1) < AimSpread.degrees(l), "level " + l);
        double first = AimSpread.degrees(1) - AimSpread.degrees(11), last = AimSpread.degrees(49) - AimSpread.degrees(59);
        assertTrue(first > last);
    }

    @Test
    void aStrayIsClampedToAFewSpreads() {
        assertEquals(AimSpread.NOVICE * AimSpread.CLAMP, AimSpread.stray(1, 10), 1e-9);
        assertEquals(-AimSpread.NOVICE * AimSpread.CLAMP, AimSpread.stray(1, -10), 1e-9);
        assertEquals(0, AimSpread.stray(AimSpread.STEADY, 2), 1e-9);
    }

    @Test
    void aHeavyGunOnTheMoveStraysWideAndClamped() {
        assertTrue(AimSpread.ON_THE_MOVE > AimSpread.NOVICE);
        assertEquals(AimSpread.ON_THE_MOVE, AimSpread.onTheMove(1), 1e-9);
        assertEquals(-AimSpread.ON_THE_MOVE * AimSpread.CLAMP, AimSpread.onTheMove(-10), 1e-9);
    }
}
