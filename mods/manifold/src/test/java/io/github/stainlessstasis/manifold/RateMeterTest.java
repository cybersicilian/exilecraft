package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.RateMeter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The adapters' moving mean over the last minute (#1144). */
class RateMeterTest {
    private static final double TOLERANCE = 1e-9;

    /** {@code perTick} items, one batch a tick, over ticks {@code from + 1} to {@code to}. */
    private static void feed(RateMeter meter, long from, long to, double perTick) {
        for (long tick = from + 1; tick <= to; tick++) meter.add(tick, perTick);
    }

    @Test
    void aSteadyFlowReadsAsItsRate() {
        RateMeter meter = new RateMeter(0);
        feed(meter, 0, 5_000, 0.5);
        assertEquals(0.5, meter.perTick(5_000), TOLERANCE);
        assertEquals(RateMeter.WINDOW_TICKS, meter.observedTicks(5_000), RateMeter.BUCKET_TICKS);
    }

    @Test
    void aWatchShorterThanAMinuteUsesWhatItSaw() {
        RateMeter meter = new RateMeter(1_000);
        feed(meter, 1_000, 1_200, 2);
        assertEquals(200, meter.observedTicks(1_200));
        assertEquals(2, meter.perTick(1_200), TOLERANCE);
    }

    @Test
    void nothingSeenYetIsZero() {
        RateMeter meter = new RateMeter(40);
        assertEquals(0, meter.perTick(40));
        assertEquals(0, meter.perTick(400));
    }

    @Test
    void aBurstCountsOverTheTicksAroundIt() {
        RateMeter meter = new RateMeter(0);
        meter.add(30, 64); // a funnel moving a whole stack at once
        assertEquals(64.0 / 600, meter.perTick(600), TOLERANCE);
    }

    @Test
    void theWindowForgetsWhatIsOlderThanAMinute() {
        RateMeter meter = new RateMeter(0);
        feed(meter, 0, 1_800, 1);          // 90 s at 1 a tick
        assertEquals(0.5, meter.perTick(2_400), 0.02); // then 30 s idle: half the last minute was busy
        assertEquals(0, meter.perTick(3_000 + RateMeter.BUCKET_TICKS), TOLERANCE); // a minute and a bucket idle
    }

    @Test
    void aLongGapClearsEveryBucket() {
        RateMeter meter = new RateMeter(0);
        feed(meter, 0, 600, 1);
        meter.add(1_000_000, 3);
        assertEquals(3.0 / meter.observedTicks(1_000_000), meter.perTick(1_000_000), TOLERANCE);
    }

    @Test
    void restartForgetsTheOldWatch() {
        RateMeter meter = new RateMeter(0);
        feed(meter, 0, 600, 4);
        meter.restart(600);
        feed(meter, 600, 700, 1);
        assertEquals(1, meter.perTick(700), TOLERANCE);
        assertEquals(100, meter.observedTicks(700));
    }
}
