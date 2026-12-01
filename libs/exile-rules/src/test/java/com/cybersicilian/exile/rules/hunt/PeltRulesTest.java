package com.cybersicilian.exile.rules.hunt;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PeltRulesTest {
    @Test
    void aCoinFlipUntilHuntingIsMastered() {
        assertTrue(PeltRules.drops(0, 0.0));
        assertTrue(PeltRules.drops(98, 0.49));
        assertFalse(PeltRules.drops(98, 0.5));
        assertFalse(PeltRules.drops(1, 0.99));
    }

    @Test
    void everyKillAtNinetyNine() {
        assertTrue(PeltRules.drops(99, 0.0));
        assertTrue(PeltRules.drops(99, 0.999));
    }

    @Test
    void theBigFiveHaveTheirOwnRugs() {
        assertEquals("tiger", PeltRules.pattern("alexsmobs:tiger"));
        assertEquals("tiger", PeltRules.pattern("naturalist:tiger"));
        assertEquals("rhinoceros", PeltRules.pattern("alexsmobs:rhinoceros"));
        assertEquals(PeltRules.TINTED, PeltRules.pattern("alexsmobs:seal"));
        assertEquals(PeltRules.TINTED, PeltRules.pattern("minecraft:cow"));
        for (String s : new String[] {"alexsmobs:tiger", "alexsmobs:snow_leopard", "alexsmobs:gorilla",
                "alexsmobs:elephant", "alexsmobs:rhinoceros"}) {
            assertTrue(PeltRules.patterns().contains(PeltRules.pattern(s)), s);
        }
        assertEquals(PeltRules.TINTED, PeltRules.patterns().get(0));
    }
}
