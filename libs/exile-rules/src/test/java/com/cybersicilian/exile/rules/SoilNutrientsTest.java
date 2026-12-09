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

    @Test void growthEasesAsTheSoilEmpties() {
        SoilNutrients demand = new SoilNutrients(0.04, 0.02, 0);
        SoilNutrients comfort = new SoilNutrients(0.6, 0.6, 0.6).scaled(0.5);
        assertEquals(1, new SoilNutrients(0.5, 0.5, 0).growthOdds(demand, comfort), 1e-9, "full above comfort");
        assertEquals(0.5, new SoilNutrients(0.15, 0.5, 0).growthOdds(demand, comfort), 1e-9, "half at half comfort");
        double nearlySpent = new SoilNutrients(0.03, 0.5, 0).growthOdds(demand, comfort);
        assertTrue(nearlySpent > 0 && nearlySpent < 0.2, "slow, not stopped, below one stage's draw: " + nearlySpent);
        assertEquals(0, new SoilNutrients(0, 0.5, 0).growthOdds(demand, comfort), 1e-9, "a spent nutrient stops it");
        assertEquals(1, SoilNutrients.EMPTY.growthOdds(SoilNutrients.EMPTY, comfort), 1e-9, "nothing drawn, nothing limits");
    }

    @Test void drainageWashesASurplusOutAtItsOwnPace() {
        SoilNutrients base = new SoilNutrients(0.4, 0.4, 0.4);
        SoilNutrients soil = new SoilNutrients(0.8, 0.2, 0.4);
        SoilNutrients sandy = soil.recoveredToward(base, 0.1, 0.2);
        assertEquals(0.6, sandy.nitrogen(), 1e-9, "the surplus washes out at the drainage rate");
        assertEquals(0.3, sandy.phosphorus(), 1e-9, "a shortfall recovers at the recovery rate");
        assertEquals(0.75, soil.recoveredToward(base, 0.1, 0.05).nitrogen(), 1e-9, "a clay holds it");
    }
}
