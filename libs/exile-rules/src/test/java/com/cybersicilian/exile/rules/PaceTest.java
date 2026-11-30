package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaceTest {
    private static final Pace P = Pace.DEFAULTS;

    @Test
    void cropsKeepAThirdOfTheirGrowth() {
        int kept = 0;
        for (int i = 0; i < 300; i++) if (!P.holdsBack(1.0, i / 300.0)) kept++;
        assertEquals(100, kept);
    }

    @Test
    void paceMultipliesTheIrrigationShare() {
        double parched = Irrigation.growth(Irrigation.Field.PARCHED, Irrigation.Tuning.DEFAULTS);
        assertEquals(1.0 / 9.0, P.growth(parched), 1e-9);
        assertEquals(1.0 / 3.0, P.growth(Irrigation.growth(Irrigation.Field.WATERED, Irrigation.Tuning.DEFAULTS)), 1e-9);
    }

    @Test
    void vanillaPaceHoldsNothingBack() {
        for (int i = 0; i < 100; i++) assertFalse(Pace.VANILLA.holdsBack(1.0, i / 100.0));
        assertEquals(1.0, Pace.VANILLA.burn(1.0));
    }

    @Test
    void foodKeepsThreeTimesLongerAndPreservingStacks() {
        Spoilage.Shelf cooked = P.shelf(Spoilage.FoodGroup.COOKED.shelf());
        assertEquals(9.0, cooked.freshDays(), 1e-9);
        assertEquals(24.0, cooked.rotDays(), 1e-9);
        assertEquals(72.0, Spoilage.Preservation.SALTED.apply(cooked).rotDays(), 1e-9);
        assertSame(Spoilage.Shelf.NEVER, P.shelf(Spoilage.Shelf.NEVER));
    }

    @Test
    void caloriesBurnAtHalfTheRate() {
        assertEquals(0.5, P.burn(1.0), 1e-9);
        assertEquals(2.0, P.burn(4.0), 1e-9);
    }

    @Test
    void badNumbersFallBackToSafeOnes() {
        Pace odd = new Pace(4, -1, 0);
        assertEquals(1.0, odd.cropGrowth());
        assertEquals(0.0, odd.calorieBurn());
        assertEquals(1.0, odd.shelfLife());
        assertTrue(new Pace(0, 1, 1).holdsBack(1.0, 0.0));
    }
}
