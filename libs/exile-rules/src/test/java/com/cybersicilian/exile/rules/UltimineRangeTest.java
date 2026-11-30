package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UltimineRangeTest {
    @Test
    void rangeFollowsTheMiningSteps() {
        assertEquals(3, UltimineRange.blocks(1), "below 10 the config's floor");
        assertEquals(3, UltimineRange.blocks(10));
        assertEquals(3, UltimineRange.blocks(29));
        assertEquals(8, UltimineRange.blocks(30), "Mining 30 mines 8");
        assertEquals(16, UltimineRange.blocks(45));
        assertEquals(24, UltimineRange.blocks(60));
        assertEquals(32, UltimineRange.blocks(70));
        assertEquals(48, UltimineRange.blocks(85));
        assertEquals(64, UltimineRange.blocks(99));
        assertEquals(64, UltimineRange.blocks(100));
    }

    @Test
    void bonusIsWhatCoreAddsToTheFloorAndNeverShrinks() {
        assertEquals(0, UltimineRange.bonus(0));
        assertEquals(5, UltimineRange.bonus(30));
        for (int l = 1; l <= 100; l++) assertTrue(UltimineRange.blocks(l) >= UltimineRange.blocks(l - 1));
    }
}
