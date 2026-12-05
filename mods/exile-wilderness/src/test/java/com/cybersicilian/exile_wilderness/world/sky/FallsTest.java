package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Waterfalls in the Welkin end in the air, short of the cloud sea (docs/welkin.md). */
class FallsTest {
    private static final Falls FALLS = Falls.DEFAULT;

    @Test
    void aFallRunsItsDropThenEnds() {
        int y = 420;
        for (int above = 0; above < FALLS.maxDrop(); above++) {
            assertFalse(FALLS.ends(y, above), "still falling after " + above);
        }
        assertTrue(FALLS.ends(y, FALLS.maxDrop()));
    }

    @Test
    void noFallReachesTheCloudSea() {
        assertTrue(FALLS.floor() >= Welkin.SEA_TOP + DeckRules.FADE, "falls end where the sea shows whole");
        assertTrue(FALLS.ends(FALLS.floor(), 1), "a short fall low over the sea ends at the floor");
        assertFalse(FALLS.ends(FALLS.floor() + 1, 1));
    }
}
