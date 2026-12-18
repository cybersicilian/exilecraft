package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The darkening sea (docs/oceans.md, Wave 3): sunlit water as vanilla's, midnight water near black and close. */
class DepthRulesTest {
    @Test
    void sunlitWaterIsVanillas() {
        for (double d = -40; d <= DepthRules.TWILIGHT; d += 2) {
            assertEquals(0f, DepthRules.dark(d, false));
        }
        assertEquals(1f, DepthRules.colour(0f));
        assertEquals(96f, DepthRules.fogEnd(96f, 0f));
    }

    @Test
    void midnightWaterIsDarkAndClose() {
        assertEquals(1f, DepthRules.dark(DepthRules.MIDNIGHT, false));
        assertEquals(1f, DepthRules.dark(400, false));
        assertEquals(DepthRules.EMBER, DepthRules.colour(1f), 1e-6);
        assertEquals(DepthRules.IN_THE_DARK, DepthRules.fogEnd(96f, 1f), 1e-3);
    }

    @Test
    void itDarkensEvenlyOnTheWayDown() {
        float before = 0f;
        for (double d = 0; d <= 100; d += 0.5) {
            float now = DepthRules.dark(d, false);
            assertTrue(now >= before && now - before < 0.03f, "at " + d);
            before = now;
        }
    }

    @Test
    void theFogNeverOpens() {
        for (float dark = 0; dark <= 1f; dark += 0.05f) {
            assertTrue(DepthRules.fogEnd(96f, dark) <= 96f);
            assertEquals(12f, DepthRules.fogEnd(12f, dark), "fog already nearer than the dark is left alone");
        }
    }

    @Test
    void neitherWorldsEndIsEverInSight() {
        for (float dark : new float[] {0.5f, 1f}) { // aided eyes and bare ones, in midnight water
            for (double eye = Fathom.CROSS_DOWN - 12; eye <= 0; eye += 0.5) {
                assertTrue(eye - DepthRules.fog(false, eye, 96f, dark) > Fathom.OVERWORLD_END, "overworld at " + eye);
            }
            for (double eye = -60; eye <= Fathom.CROSS_UP + 4; eye += 0.5) {
                assertTrue(eye + DepthRules.fog(true, eye, 96f, dark) < Fathom.TOP, "Fathom at " + eye);
            }
        }
        assertEquals(DepthRules.IN_THE_DARK, DepthRules.fog(true, -400, 96f, 1f), 1e-3, "the deep Fathom is as dark as midnight");
    }

    @Test
    void aidedEyesLoseHalfAsMuch() {
        assertEquals(0.5f, DepthRules.dark(DepthRules.MIDNIGHT, true));
    }
}
