package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GearRepairTest {
    @Test void brokenRepairCostsCapacityAndMasteryEliminatesLoss() {
        assertEquals(90, GearRepair.repairedMaximum(100, true, 1));
        assertEquals(95, GearRepair.repairedMaximum(100, true, 50));
        assertEquals(100, GearRepair.repairedMaximum(100, true, 100));
        assertEquals(100, GearRepair.repairedMaximum(100, false, 1));
        assertEquals(1, GearRepair.repairedMaximum(1, true, 1));
        assertEquals(Integer.MAX_VALUE, GearRepair.repairedMaximum(Integer.MAX_VALUE, true, 100));
    }

    @Test void oneMaterialRepairsWithoutUnderflow() {
        assertEquals(75, GearRepair.repairedDamage(100, 100));
        assertEquals(0, GearRepair.repairedDamage(4, 1));
        assertEquals(0, GearRepair.repairedDamage(1, 1));
        assertThrows(IllegalArgumentException.class, () -> GearRepair.repairedMaximum(0, true, 1));
    }
}
