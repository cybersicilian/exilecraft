package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeckRulesTest {
    private static final float FAR = 192f;
    /** The furthest an eye goes past a crossing before the move lands: a fast flyer's two ticks. */
    private static final double OVERSHOOT = 6;

    @Test
    void insideTheCloudYouSeeAWayNotAWhiteout() {
        for (double eye = Welkin.DECK_BASE; eye <= Welkin.CROSS_UP + Welkin.EYE; eye += 0.5) {
            assertEquals(DeckRules.IN_CLOUD, DeckRules.fog(false, eye, FAR), 0.01f, "overworld eye at " + eye);
        }
        // Near the way down the fog keeps short of the Welkin's floor, so you see a little less there.
        for (double eye = Welkin.CROSS_DOWN + Welkin.EYE; eye <= Welkin.SEA_TOP; eye += 0.5) {
            assertTrue(DeckRules.fog(true, eye, FAR) > 2 * DeckRules.NEAREST, "Welkin eye at " + eye);
        }
        for (double eye = Welkin.FLOOR + DeckRules.IN_CLOUD + DeckRules.SPARE; eye <= Welkin.SEA_TOP; eye += 0.5) {
            assertEquals(DeckRules.IN_CLOUD, DeckRules.fog(true, eye, FAR), 0.5f, "Welkin eye at " + eye);
        }
        assertTrue(DeckRules.IN_CLOUD > 4 * DeckRules.NEAREST);
    }

    @Test
    void neitherWorldsEdgeIsEverInSight() {
        // Anywhere in the cloud, overshoot included, the fog ends short of where the world stops.
        for (double eye = Welkin.DECK_BASE; eye <= Welkin.CROSS_UP + Welkin.JUMP_ROOM + Welkin.EYE + OVERSHOOT; eye += 0.25) {
            assertTrue(DeckRules.fog(false, eye, FAR) <= Welkin.OVERWORLD_TOP - eye, "overworld eye at " + eye);
        }
        for (double eye = Welkin.CROSS_DOWN + Welkin.EYE - OVERSHOOT; eye <= Welkin.SEA_TOP; eye += 0.25) {
            assertTrue(DeckRules.fog(true, eye, FAR) <= Math.max(DeckRules.NEAREST, eye - Welkin.FLOOR),
                    "Welkin eye at " + eye);
        }
    }

    @Test
    void theCrossingIsInsideTheCloudOnBothSides() {
        double up = Welkin.CROSS_UP + Welkin.EYE;
        double down = Welkin.CROSS_DOWN + Welkin.EYE;
        assertEquals(0f, DeckRules.undersideShown(up));
        assertEquals(0f, DeckRules.undersideShown(down));
        assertEquals(0f, DeckRules.seaShown(up), "arriving in the Welkin, the sea's top is still overhead");
        assertEquals(0f, DeckRules.seaShown(down));
        assertEquals(1f, DeckRules.depth(false, up));
        assertEquals(1f, DeckRules.depth(true, down));
    }

    @Test
    void theSheetsShowFromOutsideAndFadeAtTheirFaces() {
        assertEquals(1f, DeckRules.undersideShown(Welkin.DECK_BASE - DeckRules.FADE));
        assertEquals(0f, DeckRules.undersideShown(Welkin.DECK_BASE));
        assertEquals(0f, DeckRules.seaShown(Welkin.SEA_TOP));
        assertEquals(1f, DeckRules.seaShown(Welkin.SEA_TOP + DeckRules.FADE));
    }

    @Test
    void openAirKeepsItsOwnFog() {
        assertEquals(FAR, DeckRules.fog(false, 100, FAR), 0.01f);
        assertEquals(FAR, DeckRules.fog(false, Welkin.FOG_BELOW, FAR), 0.01f);
        assertEquals(FAR, DeckRules.fog(true, Welkin.FOG_ABOVE, FAR), 0.01f);
        assertEquals(FAR, DeckRules.fog(true, 800, FAR), 0.01f);
        assertTrue(DeckRules.fog(true, Welkin.SEA_TOP + 12, FAR) > DeckRules.IN_CLOUD, "clearing above the sea");
    }

    @Test
    void fogClosesFromTheFarPlaneToTheCloud() {
        assertEquals(192f, DeckRules.fogEnd(192f, 5f, 0f), 0.01f);
        assertEquals(5f, DeckRules.fogEnd(192f, 5f, 1f), 0.01f);
        assertTrue(DeckRules.fogEnd(192f, 5f, 0.4f) > DeckRules.fogEnd(192f, 5f, 0.6f));
        float last = Float.MAX_VALUE;
        for (double eye = Welkin.FOG_BELOW; eye <= Welkin.DECK_BASE; eye += 1) {
            float f = DeckRules.fog(false, eye, FAR);
            assertTrue(f <= last, "the fog only closes on the way up, eye at " + eye);
            last = f;
        }
    }

    @Test
    void mountainsGatherCloudAndFloatingThingsDoNot() {
        assertTrue(DeckRules.grounded(y -> false, 256));
        assertTrue(DeckRules.grounded(y -> y > 200 && y <= 210, 256), "a cave in a mountain");
        assertFalse(DeckRules.grounded(y -> y < 230 && y > 150, 256), "an island over land");
        assertFalse(DeckRules.grounded(y -> y < 240, 256), "an island over a deep valley");
    }
}
