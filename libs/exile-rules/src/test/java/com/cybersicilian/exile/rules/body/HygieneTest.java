package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.FoodTier;
import org.junit.jupiter.api.Test;

/** Grimy: dirty hands poison hand food, cost more in town, and grimy and sick is turned away (#855). */
class HygieneTest {
    @Test
    void grimyHandFoodRollsHigher() {
        assertEquals(0.1 + Hygiene.GRIMY_POISON, Hygiene.poisonChance(0.1, FoodTier.RAW, true), 1e-9);
        assertEquals(Hygiene.GRIMY_POISON, Hygiene.poisonChance(0, FoodTier.CAMPFIRE, true), 1e-9);
        assertEquals(0.1, Hygiene.poisonChance(0.1, FoodTier.RAW, false), 1e-9, "clean hands add nothing");
        assertEquals(0.1, Hygiene.poisonChance(0.1, FoodTier.COOKED, true), 1e-9, "a plated meal isn't hand food");
        assertEquals(1.0, Hygiene.poisonChance(0.95, FoodTier.RAW, true), 1e-9);
    }

    @Test
    void townsfolk() {
        assertTrue(Hygiene.priceFactor(true) > Hygiene.priceFactor(false));
        assertTrue(Hygiene.refusesService(true, true));
        assertFalse(Hygiene.refusesService(true, false));
        assertFalse(Hygiene.refusesService(false, true));
    }
}
