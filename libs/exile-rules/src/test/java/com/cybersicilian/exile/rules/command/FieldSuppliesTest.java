package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.command.FieldSupplies.Binding;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FieldSuppliesTest {
    @Test void tiesArePairsAndTwistingNeedsThreeRealFibres() {
        assertEquals(Binding.WAIT, FieldSupplies.binding(1, 1, 2, 0));
        assertEquals(Binding.BARK, FieldSupplies.binding(1, 2, 3, 2));
        assertEquals(Binding.CORD, FieldSupplies.binding(2, 2, 3, 2));
        assertEquals(Binding.TWIST, FieldSupplies.binding(1, 0, 3, 75));
        assertEquals(Binding.WAIT, FieldSupplies.binding(1, 0, 2, 1));
        assertEquals(Binding.PEEL, FieldSupplies.binding(1, 1, 0, 1));
    }

    @Test void exhaustedGrassCanStillPayForARealBinding() {
        long logs = 75, strips = 0, stripped = 0;
        assertEquals(Binding.PEEL, FieldSupplies.binding(0, strips, 0, logs));
        logs -= 2;
        stripped += 2;
        strips += 2;
        assertEquals(Binding.BARK, FieldSupplies.binding(0, strips, 0, logs));
        assertEquals(75, logs + stripped);
        assertEquals(4, FieldSupplies.cover(26, 0, 40));
    }

    @Test void reserveLastSeedAndWholeBakingBatchesEvenWithOddHouseholdCounts() {
        for (int meals = 0; meals <= 8; meals++)
            for (int held = 0; held <= 48; held++)
                for (int cells = 0; cells <= 8; cells++) {
                    int n = FieldSupplies.cover(held, meals, cells);
                    int protectedSeeds = Math.min(held, 1 + 4 * ((meals + 1) / 2));
                    assertTrue(n >= 0 && n <= 4 && n <= cells);
                    assertTrue(held - n >= protectedSeeds);
                    assertTrue(n == 4 || n == cells || held - n == protectedSeeds);
                }
        assertEquals(0, FieldSupplies.cover(9, 3, 10));
        assertEquals(1, FieldSupplies.cover(10, 3, 10));
        assertEquals(0, FieldSupplies.cover(0, Integer.MAX_VALUE, Integer.MAX_VALUE));
    }
}
