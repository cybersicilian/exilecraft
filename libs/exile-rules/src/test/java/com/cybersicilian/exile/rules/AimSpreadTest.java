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
    void everyShooterCanReleaseStraightAndTheSightRepeatsExactly() {
        for (int shooter : new int[]{0, 1, 7, 789112, -1}) {
            for (int level = 1; level <= 99; level++) {
                int still = 0;
                double width = AimSpread.degrees(level);
                for (int t = -10; t < AimSpread.PERIOD - 10; t++) {
                    var point = AimSpread.sight(width, t, shooter);
                    assertEquals(point, AimSpread.sight(width, t + AimSpread.PERIOD, shooter));
                    if (point.equals(AimSpread.Offset.CENTRE)) still++;
                    assertTrue(Math.hypot(point.right(), point.up()) <= Math.tan(Math.toRadians(width)) + 1e-10);
                }
                assertEquals(level < AimSpread.STEADY ? AimSpread.REST : AimSpread.PERIOD, still);
            }
        }
    }

    @Test
    void practiceNarrowsTheSamePathAndTheHeavyWeaponStillSettles() {
        for (int t = 0; t < AimSpread.PERIOD; t++) {
            var first = AimSpread.sight(AimSpread.NOVICE, t, 0);
            var trained = AimSpread.sight(AimSpread.degrees(42), t, 0);
            var moving = AimSpread.sight(AimSpread.ON_THE_MOVE, t, 0);
            assertTrue(first.up() * trained.up() >= 0 && first.right() * trained.right() >= 0);
            assertTrue(Math.hypot(trained.up(), trained.right()) <= Math.hypot(first.up(), first.right()));
            assertEquals(t < AimSpread.REST, moving.equals(AimSpread.Offset.CENTRE));
        }
    }
}
