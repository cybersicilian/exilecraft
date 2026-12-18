package com.cybersicilian.exile_wilderness.world.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A malignance's reach (docs/places/fortress-of-solitude.md, "The malignance"): whole near, thinner out, bounded. */
class TaintTest {
    private static final Taint TAINT = new Taint(1000, -2000, 160, 448);

    @Test
    void wholeInTheCoreAndGoneAtTheReach() {
        assertEquals(1, TAINT.strength(1000, -2000));
        assertEquals(1, TAINT.strength(1160, -2000));
        assertEquals(0.5, TAINT.strength(1000 + 304, -2000), 1e-9);
        assertEquals(0, TAINT.strength(1448, -2000));
        assertEquals(0, TAINT.strength(9000, 9000));
    }

    @Test
    void neverGrowsWithDistance() {
        double last = 1;
        for (int d = 0; d <= 600; d++) {
            double s = TAINT.strength(1000, -2000 + d);
            assertTrue(s <= last, "stronger at " + d + " than a block nearer");
            last = s;
        }
    }

    @Test
    void takesEveryColumnInTheCoreAndNonePastTheReach() {
        for (double blot = 0; blot < 1; blot += 0.01) {
            assertTrue(TAINT.takes(1100, -2000, blot));
            assertFalse(TAINT.takes(1000, -2000 + 448, blot));
            assertFalse(TAINT.takes(1000, -2000 + 5000, blot));
        }
    }

    @Test
    void takesAShareOfTheGroundNearItsStrength() {
        int taken = 0;
        for (int i = 0; i < 1000; i++) {
            if (TAINT.takes(1000 + 304, -2000, i / 1000.0)) {
                taken++;
            }
        }
        assertEquals(525, taken, 2); // strength 0.5, and the blot's edge is a twentieth generous
    }

    @Test
    void rulesAnIslandItHalfTakes() {
        assertTrue(TAINT.rules(1000 + 300, -2000));
        assertFalse(TAINT.rules(1000 + 310, -2000));
    }

    @Test
    void seepsDeeperNearer() {
        assertEquals(6, TAINT.seep(1000, -2000));
        assertEquals(1, TAINT.seep(1000 + 440, -2000));
    }

    @Test
    void aReachInsideTheCoreIsPushedOut() {
        Taint t = new Taint(0, 0, 100, 50);
        assertEquals(1, t.strength(100, 0));
        assertEquals(0, t.strength(101, 0));
    }
}
