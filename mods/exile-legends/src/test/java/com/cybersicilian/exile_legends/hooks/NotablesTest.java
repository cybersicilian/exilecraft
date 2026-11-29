package com.cybersicilian.exile_legends.hooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NotablesTest {
    @Test
    void ordinals() {
        assertEquals("first", Notables.ordinal(1));
        assertEquals("twentieth", Notables.ordinal(20));
        assertEquals("21st", Notables.ordinal(21));
        assertEquals("42nd", Notables.ordinal(42));
        assertEquals("113th", Notables.ordinal(113));
        assertEquals("0th", Notables.ordinal(0));
    }

    @Test
    void articlesAndCase() {
        assertEquals("the Plains", Notables.withArticle("Plains"));
        assertEquals("The End", Notables.withArticle("The End"));
        assertEquals("in the first autumn", Notables.lowerFirst("In the first autumn"));
        assertTrue(Notables.BOSS_IDS.contains("exile_frontier:tolling_ring"));
    }
}
