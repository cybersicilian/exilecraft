package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeckRulesTest {
    @Test
    void bothSidesOfTheCrossingAreWhite() {
        assertEquals(1f, DeckRules.closed(Welkin.FLOOR, Welkin.FOG_BELOW, Welkin.WHITE_FROM));
        assertEquals(1f, DeckRules.closed(Welkin.CROSS_UP, Welkin.FOG_ABOVE, Welkin.WHITE_TO));
        assertEquals(1f, DeckRules.closed(Welkin.SEA_TOP, Welkin.FOG_ABOVE, Welkin.WHITE_TO));
        assertEquals(0f, DeckRules.closed(Welkin.FOG_BELOW, Welkin.FOG_BELOW, Welkin.WHITE_FROM));
        assertEquals(0f, DeckRules.closed(Welkin.FOG_ABOVE, Welkin.FOG_ABOVE, Welkin.WHITE_TO));
    }

    @Test
    void fogClosesFromTheFarPlaneToTheWhiteout() {
        assertEquals(192f, DeckRules.fogEnd(192f, 5f, 0f), 0.01f);
        assertEquals(5f, DeckRules.fogEnd(192f, 5f, 1f), 0.01f);
        assertTrue(DeckRules.fogEnd(192f, 5f, 0.4f) > DeckRules.fogEnd(192f, 5f, 0.6f));
    }

    @Test
    void mountainsGatherCloudAndFloatingThingsDoNot() {
        assertTrue(DeckRules.grounded(y -> false, 256));
        assertTrue(DeckRules.grounded(y -> y > 200 && y <= 210, 256), "a cave in a mountain");
        assertFalse(DeckRules.grounded(y -> y < 230 && y > 150, 256), "an island over land");
        assertFalse(DeckRules.grounded(y -> y < 240, 256), "an island over a deep valley");
    }
}
