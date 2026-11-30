package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.PollutionAccumulator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PollutionAccumulatorTest {
    @Test
    void holdsSmallAmountsUntilASecondOfRunning() {
        PollutionAccumulator air = new PollutionAccumulator();
        for (int tick = 1; tick < 20; tick++) assertEquals(0, air.accrue(6, 1), "nothing out before a second's worth");
        assertEquals(0.1, air.accrue(6, 1), 1e-12, "6 per minute for one second");
        assertEquals(0, air.pending());
    }

    @Test
    void theTotalIsTheSameForLiveTicksAndMeasuredSteps() {
        PollutionAccumulator live = new PollutionAccumulator();
        PollutionAccumulator measured = new PollutionAccumulator();
        double liveTotal = 0, measuredTotal = 0;
        for (int tick = 0; tick < 1200; tick++) liveTotal += live.accrue(2, 1);
        for (int step = 0; step < 60; step++) measuredTotal += measured.accrue(2, 20);
        assertEquals(2, liveTotal, 1e-9, "a minute of running at 2 per minute");
        assertEquals(liveTotal, measuredTotal, 1e-9);
    }

    @Test
    void aLongCraftEmitsAtOnceAndScrubbingIsNegative() {
        PollutionAccumulator air = new PollutionAccumulator();
        assertEquals(1.5, air.accrue(0.5, 3600), 1e-12, "a three-minute craft at 0.5 per minute");
        assertEquals(-0.1, air.accrue(-6, 20), 1e-12);
    }
}
