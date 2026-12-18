package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.sky.Lift;
import org.junit.jupiter.api.Test;

/** The deep sea's sounding (docs/oceans.md, Wave 3): land and shelf untouched, deeps sunk, smooth, never under the floor. */
class SoundingTest {
    private static final Sounding SHAPE = Sounding.DEFAULT;
    private static final int SEA = 63;
    /** Under this the overworld's generator pours lava, not water. */
    private static final int LAVA = -54;

    @Test
    void landAndTheShelfAreUntouched() {
        for (double h = SHAPE.from(); h <= 400; h += 3.5) {
            assertEquals(h, SHAPE.sink(h), 1e-9);
        }
    }

    @Test
    void theDeepsAreDeep() {
        assertTrue(SEA - SHAPE.sink(38) < 30, "just past the shelf the floor has barely dropped");
        assertTrue(SEA - SHAPE.sink(30) > 45, "a 33-deep basin is past 45 deep");
        assertTrue(SEA - SHAPE.sink(20) > 80, "a 43-deep basin is past 80 deep");
        assertTrue(SEA - SHAPE.sink(10) > 95, "the old deepest sea is near 100 deep");
    }

    @Test
    void nothingGoesUnderTheFloorOrIntoTheLava() {
        assertTrue(SHAPE.floor() > LAVA + 8, "the floor stands clear of the lava");
        for (double h = SHAPE.from(); h >= SHAPE.floor(); h -= 0.25) {
            assertTrue(SHAPE.sink(h) >= SHAPE.floor(), "under the floor at " + h);
        }
    }

    @Test
    void nothingIsEverRaised() {
        for (double h = 64; h >= -64; h -= 0.25) {
            assertTrue(SHAPE.sink(h) <= h, "raised at " + h);
        }
    }

    @Test
    void theFloorFallsSmoothlyAndNeverRises() {
        double before = SHAPE.sink(SHAPE.from());
        for (double h = SHAPE.from(); h >= -64; h -= 0.5) {
            double now = SHAPE.sink(h);
            assertTrue(now <= before + 1e-9, "the floor rose going seaward at " + h);
            assertTrue(before - now < 3, "a cliff in the curve at " + h);
            before = now;
        }
    }

    @Test
    void theDeepestBasinsAreNotAFlatPan() {
        assertTrue(SHAPE.sink(16) - SHAPE.sink(8) > 1, "the floor still falls where it nears its limit");
    }

    @Test
    void offsetsRoundTrip() {
        for (double o = -1.4; o <= 1; o += 0.01) {
            assertEquals(SHAPE.sink(Lift.height(o)), Lift.height(SHAPE.sinkOffset(o)), 1e-6);
        }
    }

    @Test
    void theHardStopStillHolds() {
        Sounding hard = new Sounding(40, 26, 62, 1.5, -40, 0);
        assertEquals(-40, hard.sink(10), 1e-9);
        assertEquals(-50, hard.sink(-50), 1e-9, "ground already under the floor stays put");
    }
}
