package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Welkin's lift (docs/welkin.md): low ground untouched, mountains of a certain size through the deck, smooth. */
class LiftTest {
    private static final Lift SHAPE = Lift.DEFAULT;

    @Test
    void groundUnderTheThresholdIsUntouched() {
        for (double h = -64; h <= SHAPE.from(); h += 7) {
            assertEquals(h, SHAPE.lift(h), 1e-9);
        }
    }

    @Test
    void onlyMountainsOfACertainSizeReachTheCloudSea() {
        assertTrue(SHAPE.lift(256) < Welkin.SEA_TOP, "a 256 mountain stays in the deck");
        assertTrue(SHAPE.lift(270) > Welkin.SEA_TOP, "a 270 mountain stands above the cloud sea");
        assertTrue(SHAPE.lift(368) > 1000, "the tallest ground goes far past the build limit");
        assertTrue(SHAPE.lift(368) < Welkin.FLOOR + 1024, "and stays inside the Welkin");
    }

    @Test
    void theLiftRisesSmoothlyAndNeverFalls() {
        double before = SHAPE.lift(SHAPE.from());
        for (double h = SHAPE.from(); h <= 400; h += 0.5) {
            double now = SHAPE.lift(h);
            assertTrue(now >= before, "monotone at " + h);
            assertTrue(now - before < 12, "no cliff in the curve at " + h);
            before = now;
        }
    }

    @Test
    void offsetsRoundTrip() {
        for (double o = -1; o <= 2; o += 0.01) {
            double h = Lift.height(o);
            assertEquals(SHAPE.lift(h), Lift.height(SHAPE.liftOffset(o)), 1e-6);
        }
    }

    @Test
    void theDeckHasHysteresis() {
        assertTrue(Welkin.FOG_BELOW < Welkin.DECK_BASE && Welkin.DECK_BASE < Welkin.FLOOR);
        assertTrue(Welkin.FLOOR < Welkin.CROSS_DOWN && Welkin.CROSS_DOWN < Welkin.CROSS_UP);
        assertTrue(Welkin.CROSS_UP < Welkin.SEA_TOP && Welkin.SEA_TOP < Welkin.FOG_ABOVE);
        assertTrue(Welkin.SEA_TOP < Welkin.OVERWORLD_TOP, "the crossing band lies where both worlds hold terrain");
        assertEquals(0, Welkin.FLOOR % 16, "the Welkin's floor is a section boundary");
    }
}
