package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.CarryWeight.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CarryWeightTest {
    @Test
    void aTagWinsOverHardness() {
        assertEquals(HEAVY, CarryWeight.of(HEAVY, 1.5f, 0)); // a Create casing is soft but tagged heavy
        assertEquals(LIGHT, CarryWeight.of(LIGHT, 5f, 0));   // a tagged-light block as hard as an anvil
        assertEquals(MEDIUM, CarryWeight.of(MEDIUM, 0f, 0));
    }

    @Test
    void untaggedBlocksFallBackToHardness() {
        assertEquals(LIGHT, CarryWeight.of(null, 2.5f, 0));  // an empty chest or barrel
        assertEquals(LIGHT, CarryWeight.of(null, 0f, 0));    // a flower pot
        assertEquals(MEDIUM, CarryWeight.of(null, 3.5f, 0)); // a furnace
        assertEquals(HEAVY, CarryWeight.of(null, 5f, 0));    // an anvil or enchanting table
        assertEquals(HEAVY, CarryWeight.of(null, -1f, 0));   // unbreakable
    }

    @Test
    void contentsOnlyEverMakeItHeavier() {
        assertEquals(MEDIUM, CarryWeight.of(null, 2.5f, 1));
        assertEquals(MEDIUM, CarryWeight.of(LIGHT, 2.5f, 26));
        assertEquals(HEAVY, CarryWeight.of(null, 2.5f, 27)); // a full chest
        assertEquals(HEAVY, CarryWeight.of(HEAVY, 0f, 3));   // never lighter than its tag
    }

    @Test
    void constructionUnlocksEachClass() {
        assertTrue(LIGHT.liftableAt(1));
        assertFalse(MEDIUM.liftableAt(19));
        assertTrue(MEDIUM.liftableAt(20));
        assertFalse(HEAVY.liftableAt(39));
        assertTrue(HEAVY.liftableAt(40));
        assertEquals("medium", MEDIUM.id());
    }

    @Test
    void onlyAMoveOfEightBlocksPays() {
        assertFalse(pays(7.9 * 7.9));
        assertTrue(pays(64));
        assertTrue(HEAVY.xp > MEDIUM.xp && MEDIUM.xp > LIGHT.xp);
    }
}
