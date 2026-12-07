package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SoilNutrientsTest {
    @Test void limitingNutrientAndRotation() {
        SoilNutrients soil = new SoilNutrients(0.1, 0.8, 0.8);
        assertEquals(0.5, soil.growthFactor(new SoilNutrients(0.2, 0.2, 0.2)), 1e-9);
        assertEquals(1, soil.growthFactor(new SoilNutrients(0, 0.2, 0.2)), 1e-9);
        SoilNutrients depleted = soil.depletedBy(new SoilNutrients(0.2, 0.2, 0.2));
        assertEquals(0, depleted.nitrogen(), 1e-9);
        assertEquals(0.6, depleted.phosphorus(), 1e-9);
        assertEquals(0.6, depleted.potassium(), 1e-9);
    }

    @Test void amendmentsSaturateIndependently() {
        assertEquals(new SoilNutrients(1, 0.5, 0.8),
                new SoilNutrients(0.9, 0.2, 0.8).amendedBy(new SoilNutrients(0.3, 0.3, 0)));
        assertEquals(1, SoilNutrients.EMPTY.growthFactor(SoilNutrients.EMPTY));
    }

    @Test void rejectsInvalidState() {
        assertThrows(IllegalArgumentException.class, () -> new SoilNutrients(Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SoilNutrients(0, -0.1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SoilNutrients(0, 0, 1.1));
    }

    @Test void fallowSoilRecoversTowardItsBase() {
        SoilNutrients base = new SoilNutrients(0.6, 0.5, 0.4);
        SoilNutrients worn = new SoilNutrients(0.1, 0.9, 0.4);
        SoilNutrients rested = worn.recoveredToward(base, 0.2);
        assertEquals(0.3, rested.nitrogen(), 1e-9);
        assertEquals(0.7, rested.phosphorus(), 1e-9);
        assertEquals(0.4, rested.potassium(), 1e-9);
        assertEquals(base, worn.recoveredToward(base, 5));
        assertSame(worn, worn.recoveredToward(base, 0));
    }
}
