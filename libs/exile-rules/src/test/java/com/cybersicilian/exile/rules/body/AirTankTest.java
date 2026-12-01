package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** #1299: a tank of air gives back the breath the water took, a millibucket at a time, until it runs dry. */
class AirTankTest {
    @Test
    void aFullBarSpendsNothing() {
        assertEquals(AirTank.TopUp.NONE, AirTank.topUp(300, 300, 1000, 5));
    }

    @Test
    void aSecondUnderWaterCostsFourMillibuckets() {
        assertEquals(new AirTank.TopUp(4, 20), AirTank.topUp(280, 300, 1000, 5), "plain drowning: 20 ticks a second");
    }

    @Test
    void theDeepsSqueezeCostsMore() {
        assertEquals(new AirTank.TopUp(12, 60), AirTank.topUp(240, 300, 1000, 5), "ten bands in the dark");
    }

    @Test
    void wholeMillibucketsRoundUpButNeverOverfill() {
        assertEquals(new AirTank.TopUp(1, 3), AirTank.topUp(297, 300, 1000, 5));
    }

    @Test
    void aNearlyEmptyTankGivesWhatItHas() {
        assertEquals(new AirTank.TopUp(2, 10), AirTank.topUp(200, 300, 2, 5));
        assertEquals(AirTank.TopUp.NONE, AirTank.topUp(200, 300, 0, 5), "dry");
    }
}
