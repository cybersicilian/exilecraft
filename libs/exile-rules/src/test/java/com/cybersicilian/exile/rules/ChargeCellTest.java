package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChargeCellTest {
    @Test
    void aFullCellGivesFortyShots() {
        assertEquals(40, ChargeCell.rounds(ChargeCell.CAPACITY));
    }

    @Test
    void partShotsDoNotCount() {
        assertEquals(0, ChargeCell.rounds(ChargeCell.PER_ROUND - 1));
        assertEquals(1, ChargeCell.rounds(ChargeCell.PER_ROUND * 2 - 1));
        assertEquals(0, ChargeCell.rounds(-5));
    }

    @Test
    void aCellGivesWhatItHoldsTowardWhatIsWanted() {
        assertEquals(6, ChargeCell.shots(ChargeCell.PER_ROUND * 10, 6));
        assertEquals(3, ChargeCell.shots(ChargeCell.PER_ROUND * 3, 6));
        assertEquals(0, ChargeCell.shots(0, 6));
    }

    @Test
    void shotsDrainTheCellButNeverBelowEmpty() {
        assertEquals(ChargeCell.CAPACITY - 2 * ChargeCell.PER_ROUND, ChargeCell.afterShots(ChargeCell.CAPACITY, 2));
        assertEquals(0, ChargeCell.afterShots(ChargeCell.PER_ROUND, 3));
    }

    @Test
    void theBarFollowsTheCharge() {
        assertEquals(0, ChargeCell.bar(0, 13));
        assertEquals(13, ChargeCell.bar(ChargeCell.CAPACITY, 13));
        assertEquals(7, ChargeCell.bar(ChargeCell.CAPACITY / 2, 13));
    }
}
